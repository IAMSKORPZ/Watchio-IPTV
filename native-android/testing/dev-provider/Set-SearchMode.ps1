param(
    [Parameter(Mandatory)][ValidatePattern('^(?:\[[0-9a-fA-F:]+\]|(?:\d{1,3}\.){3}\d{1,3}):\d{1,5}$')][string]$Device,
    [Parameter(Mandatory)][ValidateSet('Legacy', 'Indexed', 'Shadow')][string]$Mode,
    [string]$Adb = 'adb'
)

$ErrorActionPreference = 'Stop'
$package = 'com.iamskorpz.watchioiptv.local'
$value = $Mode.ToLowerInvariant()
$xml = '<map><string name="mode">' + $value + '</string></map>'

# Check the isolated installation before interrupting playback or imports.
& $Adb -s $Device shell run-as $package id | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'The isolated Local build is unavailable on this device.' }
& $Adb -s $Device shell am force-stop $package
if ($LASTEXITCODE -ne 0) { throw 'Could not stop the Local build.' }
$command = "run-as $package sh -c 'mkdir -p shared_prefs && cat > shared_prefs/watchio_search_experiment.tmp && mv -f shared_prefs/watchio_search_experiment.tmp shared_prefs/watchio_search_experiment.xml'"
$xml | & $Adb -s $Device shell -T $command
if ($LASTEXITCODE -ne 0) { throw 'Could not save the search mode.' }
Write-Output "Local search mode is $Mode. Reopen Watchio Local to apply it."
