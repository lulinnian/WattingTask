# Build a multi-resolution Windows application icon from the same paths as the in-app checkmark.
param([Parameter(Mandatory=$true)][string]$Destination)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$sizes = @(16,24,32,48,64,128,256)
$stream = [System.IO.MemoryStream]::new()
$writer = [System.IO.BinaryWriter]::new($stream)
$writer.Write([uint16]0)
$writer.Write([uint16]1)
$writer.Write([uint16]$sizes.Count)
$images = [System.Collections.Generic.List[byte[]]]::new()
$offset = 6 + 16*$sizes.Count
foreach ($size in $sizes) {
    $bitmap = [System.Drawing.Bitmap]::new($size,$size)
    $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
    $graphics.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $graphics.ScaleTransform($size / 64.0,$size / 64.0)
    $brush = [System.Drawing.Drawing2D.LinearGradientBrush]::new(
        [System.Drawing.Point]::new(3,1),[System.Drawing.Point]::new(60,63),
        [System.Drawing.Color]::FromArgb(37,184,146),[System.Drawing.Color]::FromArgb(7,89,70))
    $graphics.FillEllipse($brush,1,1,62,62)
    $pen = [System.Drawing.Pen]::new([System.Drawing.Color]::White,5.8)
    $pen.StartCap = $pen.EndCap = [System.Drawing.Drawing2D.LineCap]::Round
    $pen.LineJoin = [System.Drawing.Drawing2D.LineJoin]::Round
    $graphics.DrawLines($pen,[System.Drawing.Point[]]@([System.Drawing.Point]::new(17,33),
        [System.Drawing.Point]::new(28,43),[System.Drawing.Point]::new(47,21)))
    $png = [System.IO.MemoryStream]::new()
    $bitmap.Save($png,[System.Drawing.Imaging.ImageFormat]::Png)
    $images.Add($png.ToArray())
    $writer.Write([byte]($size%256))
    $writer.Write([byte]($size%256))
    $writer.Write([uint16]0)
    $writer.Write([uint16]1)
    $writer.Write([uint16]32)
    $writer.Write([uint32]$png.Length)
    $writer.Write([uint32]$offset)
    $offset += $png.Length
    foreach ($object in $png,$pen,$brush,$graphics,$bitmap) { $object.Dispose() }
}
foreach ($bytes in $images) { $writer.Write($bytes) }
$writer.Flush()
[System.IO.File]::WriteAllBytes($Destination,$stream.ToArray())
$writer.Dispose()
$stream.Dispose()
