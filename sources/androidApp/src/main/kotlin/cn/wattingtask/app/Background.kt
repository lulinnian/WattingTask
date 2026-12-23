package cn.wattingtask.app

import android.app.*
import android.content.*
import android.os.Build
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.app.NotificationCompat
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.work.*
import cn.wattingtask.*
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString

class PhoneVault(context: Context) : Vault {
    private val file = context.filesDir.resolve("credentials.bin")
    private val alias = "WattingTask-DAV"
    private fun key(): SecretKey {
        val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keys.getKey(alias,null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
    }
    @Synchronized override fun read(): SyncLogin? {
        if (!file.exists()) return null
        val bytes = file.readBytes()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes,0,12))
        return wire.decodeFromString(cipher.doFinal(bytes,12,bytes.size-12).decodeToString())
    }
    @Synchronized override fun save(login: SyncLogin?) {
        if (login == null) { java.nio.file.Files.deleteIfExists(file.toPath()); return }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key())
        val temp = file.resolveSibling("credentials.tmp")
        temp.writeBytes(cipher.iv + cipher.doFinal(wire.encodeToString(login).toByteArray()))
        java.nio.file.Files.move(temp.toPath(),file.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING,
            java.nio.file.StandardCopyOption.ATOMIC_MOVE)
    }
}

internal const val LIST_CHANNEL = "checklist-reminders"
private const val POSTPONE = "cn.wattingtask.app.LIST_LATER"
private const val CHANNEL = "quiet-tasks"
private const val ALARM = "cn.wattingtask.app.DUE"
private const val DONE = "cn.wattingtask.app.DONE"
private const val LATER = "cn.wattingtask.app.LATER"
private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
private const val PERIODIC = "watting-periodic"
private const val ONCE = "watting-sync"

class WattingApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var ready: Deferred<Store>
    lateinit var engine: SyncEngine
    val manager by lazy { getSystemService(AlarmManager::class.java) }
    val notices by lazy { getSystemService(NotificationManager::class.java) }
    private val mutex = Mutex()
    override fun onCreate() {
        super.onCreate()
        if (!cloudSyncEnabled) {
            // Retire only sync jobs left by previous releases, never local reminders.
            val work = WorkManager.getInstance(this)
            work.cancelUniqueWork(PERIODIC)
            work.cancelUniqueWork(ONCE)
        }
        notices.createNotificationChannel(NotificationChannel(CHANNEL,"待办提醒", NotificationManager.IMPORTANCE_LOW).apply {
            setSound(null,null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        })
        notices.createNotificationChannel(NotificationChannel(LIST_CHANNEL,"清单提醒",NotificationManager.IMPORTANCE_HIGH))
        ready = scope.async {
            val db = Room.databaseBuilder(this@WattingApp,LocalDb::class.java,"watting.db")
                .setDriver(BundledSQLiteDriver()).build()
            Store.open(db).also { engine = SyncEngine(it,PhoneVault(this@WattingApp)) }
        }
    }
    fun allowNotifications() = notices.areNotificationsEnabled() &&
        notices.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    fun allowLists() = notices.areNotificationsEnabled() &&
        notices.getNotificationChannel(LIST_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    fun exact() = Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()

    fun refresh(force: Boolean = false) {
        scope.launch {
            val store = ready.await()
            checkAlarms()
            if (!cloudSyncEnabled) return@launch
            val work = WorkManager.getInstance(this@WattingApp)
            val constraint = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            if (store.current.accountHash.isNotEmpty()) {
                work.enqueueUniquePeriodicWork(PERIODIC,ExistingPeriodicWorkPolicy.KEEP,
                    PeriodicWorkRequestBuilder<SyncWorker>(15,TimeUnit.MINUTES).setConstraints(constraint).build())
                if (force) {
                    engine.run(true)
                    checkAlarms()
                }
                else work.enqueueUniqueWork(ONCE,ExistingWorkPolicy.APPEND_OR_REPLACE,
                    OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(constraint)
                        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,1,TimeUnit.MINUTES).build())
            } else {
                work.cancelUniqueWork(PERIODIC)
                work.cancelUniqueWork(ONCE)
            }
        }
    }
    suspend fun checkAlarms() = mutex.withLock {
        val store = ready.await()
        val time = now()
        val state = store.current
        val tasksEnabled = allowNotifications()
        val listsEnabled = allowLists()
        for (n in notices.activeNotifications) {
            if (n.id == 2) {
                val list = state.lists[n.tag]
                val meta = n.notification.extras
                if (!listsEnabled || list == null || list.deleted || list.due == null || list.alarm != meta.getString("alarm"))
                    notices.cancel(n.tag,2)
                else if (list.operation != meta.getString("op")) notifyList(list,true)
                continue
            }
            val task = state.items[n.tag]
            if (n.id == 1 && (task == null || !task.active || task.operation != n.notification.extras.getString("op")))
                notices.cancel(n.tag,1)
        }
        val intent = PendingIntent.getBroadcast(this,0, Intent(this,AlarmReceiver::class.java).setAction(ALARM),FLAGS)
        manager.cancel(intent)
        if (listsEnabled) for (l in state.dueLists(time)) {
            if (notifyList(l,false)) store.listFired(l)
        }
        if (tasksEnabled) for (task in state.active()) {
            if ((state.nextAlarm(task) ?: Long.MAX_VALUE) > time) continue
            val open = PendingIntent.getActivity(this,0, Intent(this,MainActivity::class.java)
                .setData(Uri.parse("watting://tasks"))
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),FLAGS)
            fun action(type: String): PendingIntent {
                val i = Intent(this,AlarmReceiver::class.java).setAction(type)
                    .setData(Uri.parse("watting://action/${task.id}/${task.operation}"))
                return PendingIntent.getBroadcast(this,0,i,FLAGS)
            }
            val notification = NotificationCompat.Builder(this,CHANNEL)
                .setSmallIcon(R.drawable.check).setContentTitle("待办提醒").setContentText(task.title)
                .setStyle(NotificationCompat.BigTextStyle().bigText(task.title))
                .setAutoCancel(true).setSilent(true).setContentIntent(open)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .addAction(R.drawable.check,"完成",action(DONE))
                .addAction(R.drawable.check,"1 小时后",action(LATER))
                .build()
            notification.extras.putString("op",task.operation)
            try { notices.notify(task.id,1,notification) } catch (_: SecurityException) { continue }
            store.fired(task,time)
        }
        val latest=store.current
        listOfNotNull(if(tasksEnabled) latest.nextTaskAlarm() else null,
            if(listsEnabled) latest.nextListAlarm() else null).minOrNull()?.let { next ->
            val at=if(next<=time) now()+MINUTE else next
            try {
                if (exact()) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,intent)
                else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,intent)
            } catch (_: SecurityException) { manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,intent) }
        }
    }
    private fun notifyList(list: Checklist, updating: Boolean): Boolean {
        val open = PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java)
            .setData(Uri.Builder().scheme("watting").authority("list").appendPath(list.id).appendPath(list.alarm).build())
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),FLAGS)
        fun later(minutes:Int) = PendingIntent.getBroadcast(this,0,Intent(this,AlarmReceiver::class.java)
            .setAction(POSTPONE).setData(Uri.Builder().scheme("watting").authority("later")
                .appendPath(list.id).appendPath(list.alarm).appendPath(minutes.toString()).build()),FLAGS)
        val content=list.summary()
        val notification=NotificationCompat.Builder(this,LIST_CHANNEL)
            .setSmallIcon(R.drawable.check).setContentTitle("${list.name} · 清单提醒")
            .setContentText(content).setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(updating)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .addAction(R.drawable.check,"立即核对",open)
            .addAction(R.drawable.check,"5 分钟后",later(5))
            .addAction(R.drawable.check,"10 分钟后",later(10)).build()
        notification.extras.putString("op",list.operation)
        notification.extras.putString("alarm",list.alarm)
        return try { notices.notify(list.id,2,notification); true } catch (_:SecurityException){ false }
    }
}

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context,params) {
    override suspend fun doWork(): Result {
        if (!cloudSyncEnabled) return Result.success()
        val app = applicationContext as WattingApp
        app.ready.await()
        val success = app.engine.run()
        app.checkAlarms()
        return if (success || runAttemptCount > 5) Result.success() else Result.retry()
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as WattingApp
        val pending = goAsync()
        app.scope.launch {
            try {
                val store = app.ready.await()
                val parts = intent.data?.pathSegments
                if (intent.action==POSTPONE && parts?.size==3) {
                    store.postponeList(parts[0],parts[1],parts[2].toInt())
                } else if (parts?.size == 2) {
                    val task = store.current.items[parts[0]]
                    if (task != null && task.active && task.operation == parts[1]) {
                        when (intent.action) {
                            DONE -> store.complete(task)
                            LATER -> store.snooze(task, 60)
                        }
                    }
                }
                app.checkAlarms()
                if (intent.action != ALARM) app.refresh()
            } finally { pending.finish() }
        }
    }
}
