$ErrorActionPreference = "Stop"

$TAU = [Math]::PI * 2.0
$FRONT = [Math]::PI * 0.5
$BACK = [Math]::PI * 1.5
$HIT_SAFE = 0
$HIT_GAP = 1
$HIT_DANGER = 2

function Normalize([double]$angle) {
    $angle = $angle % $TAU
    if ($angle -lt 0) { $angle += $TAU }
    return $angle
}

function InArc([double]$screenAngle, [double]$center, [double]$size, [double]$rotation) {
    $visualCenter = Normalize ($center + $rotation)
    $diff = [Math]::Abs((Normalize ($screenAngle - $visualCenter)))
    if ($diff -gt [Math]::PI) { $diff = $TAU - $diff }
    return $diff -le ($size * 0.5)
}

function Classify([double]$gapCenter, [double]$gapSize, [double]$dangerCenter, [double]$dangerSize, [double]$rotation) {
    if (InArc $FRONT $gapCenter ($gapSize + 0.18) $rotation) { return $HIT_GAP }
    if ($dangerSize -gt 0 -and (InArc $FRONT $dangerCenter $dangerSize $rotation)) { return $HIT_DANGER }
    return $HIT_SAFE
}

function Assert-Eq([string]$name, [int]$actual, [int]$expected) {
    if ($actual -ne $expected) {
        throw "$name failed: got $actual expected $expected"
    }
}

$gapSize = 1.2
$dangerSize = 0.7

Assert-Eq "front gap falls" (Classify ($FRONT) $gapSize 0 $dangerSize 0) $HIT_GAP
Assert-Eq "front danger dies" (Classify 0 $gapSize ($FRONT) $dangerSize 0) $HIT_DANGER
Assert-Eq "back danger is safe" (Classify 0 $gapSize ($BACK) $dangerSize 0) $HIT_SAFE
Assert-Eq "back gap is safe" (Classify ($BACK) $gapSize 0 $dangerSize 0) $HIT_SAFE
Assert-Eq "front gap beats front danger" (Classify ($FRONT) $gapSize ($FRONT) $dangerSize 0) $HIT_GAP
Assert-Eq "green area is safe" (Classify 0 $gapSize 2.8 $dangerSize 0) $HIT_SAFE

$random = [Random]::new(7)
for ($i = 0; $i -lt 5000; $i++) {
    $rotation = $random.NextDouble() * $TAU
    $gap = Normalize ($FRONT - $rotation)
    $danger = Normalize ($BACK - $rotation)
    Assert-Eq "random front gap $i" (Classify $gap $gapSize $danger $dangerSize $rotation) $HIT_GAP

    $gap = Normalize (0.0 - $rotation)
    $danger = Normalize ($FRONT - $rotation)
    Assert-Eq "random front danger $i" (Classify $gap $gapSize $danger $dangerSize $rotation) $HIT_DANGER

    $gap = Normalize (0.0 - $rotation)
    $danger = Normalize ($BACK - $rotation)
    Assert-Eq "random back danger safe $i" (Classify $gap $gapSize $danger $dangerSize $rotation) $HIT_SAFE
}

Write-Host "Logic tests passed"
