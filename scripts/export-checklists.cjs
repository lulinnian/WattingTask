// Build the shareable offline checklist prototype with Node.js only.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const base = path.resolve(__dirname, '../docs/prototype')
const read = file => fs.readFileSync(path.join(base, file), 'utf8').replace(/\r\n/g,'\n')
const uri = file => {
  const bytes = fs.readFileSync(path.join(base, 'assets', file))
  return 'data:image/' + (file.endsWith('.svg') ? 'svg+xml' : 'png') + ';base64,' + bytes.toString('base64')
}
const styles = read('checklists.css').replace(/url\(assets\/([\w.-]+)\)/g, (_, file) => 'url(' + uri(file) + ')')
const cats = Object.fromEntries(['daily','alert','stars','sleep'].map(p=>[p,uri('cat-'+p+'.svg')]))
const code = 'const bundledCats='+JSON.stringify(cats)+';\n'+read('checklists.js').replace("assets/cat-'+pose+'.svg","'+bundledCats[pose]+'")
const script = "'sha256-" + crypto.createHash('sha256').update(code).digest('base64') + "'"
const html = read('checklists.html')
 .replace("default-src 'self' data:;", "default-src 'none'; img-src data:; script-src "+script+";")
 .replace('<link rel="stylesheet" href="checklists.css">', () => '<style>'+styles+'</style>')
 .replace('<script src="checklists.js"></script>', () => '<script>'+code+'</script>')
if (html.includes('assets/')) throw Error('Unbundled asset')
const dest = path.resolve(base,'../../out/记事簿-清单集合原型.html')
fs.mkdirSync(path.dirname(dest),{recursive:true})
fs.writeFileSync(dest,html)
console.log(dest, fs.statSync(dest).size)
