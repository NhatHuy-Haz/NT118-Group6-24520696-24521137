param(
  [Parameter(Mandatory = $true)][string]$Out,
  [Parameter(Mandatory = $true)][string]$Title,
  [Parameter(Mandatory = $true)][string]$Subtitle,
  [Parameter(Mandatory = $true)][string]$Body
)

Add-Type -AssemblyName System.Drawing

$width = 900
$height = 650
$bmp = New-Object System.Drawing.Bitmap $width, $height
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
$g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAliasGridFit

$g.Clear([System.Drawing.Color]::White)

# Header band
$headerBrush = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 45, 122, 111))
$g.FillRectangle($headerBrush, 0, 0, $width, 110)

$titleFont = New-Object System.Drawing.Font('Segoe UI', 26, [System.Drawing.FontStyle]::Bold)
$subtitleFont = New-Object System.Drawing.Font('Segoe UI', 14)
$bodyFont = New-Object System.Drawing.Font('Segoe UI', 16)
$smallFont = New-Object System.Drawing.Font('Segoe UI', 11)
$white = [System.Drawing.Brushes]::White
$dark = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 33, 37, 41))
$grey = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 110, 117, 125))

$g.DrawString('PETTIE VETERINARY CLINIC', $smallFont, $white, 40, 22)
$g.DrawString($Title, $titleFont, $white, 40, 48)

$g.DrawString($Subtitle, $subtitleFont, $grey, 40, 140)

# Body box
$boxPen = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(255, 222, 226, 230)), 2
$g.DrawRectangle($boxPen, 40, 190, $width - 80, 300)

$y = 220
foreach ($line in ($Body -split "`n")) {
  $g.DrawString($line, $bodyFont, $dark, 65, $y)
  $y += 42
}

$g.DrawString('Generated for the NT118 Pettie sample dataset.', $smallFont, $grey, 40, $height - 55)
$g.DrawString((Get-Date -Format 'yyyy-MM-dd HH:mm'), $smallFont, $grey, $width - 200, $height - 55)

$bmp.Save($Out, [System.Drawing.Imaging.ImageFormat]::Jpeg)

$g.Dispose()
$bmp.Dispose()
$headerBrush.Dispose()
$dark.Dispose()
$grey.Dispose()
$boxPen.Dispose()
$titleFont.Dispose()
$subtitleFont.Dispose()
$bodyFont.Dispose()
$smallFont.Dispose()
