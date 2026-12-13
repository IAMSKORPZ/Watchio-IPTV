param([Parameter(Mandatory)][string]$Output,[string]$Baseline,[int[]]$Sizes=@(10000,100000,250000,500000,1000000))
$ErrorActionPreference = 'Stop'
$java = "$env:USERPROFILE\.jdks\jbr-21.0.11\bin\java.exe"
$cache = "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1"
$deps = @('org.jetbrains.kotlin\kotlin-compiler-embeddable\2.2.20','org.jetbrains.kotlin\kotlin-stdlib\2.2.20','org.jetbrains.kotlin\kotlin-reflect','org.jetbrains.kotlinx\kotlinx-coroutines-core-jvm','org.jetbrains\annotations','net.sf.kxml\kxml2')
$jars = foreach ($dep in $deps) { (Get-ChildItem (Join-Path $cache $dep) -Recurse -Filter *.jar | Select-Object -Last 1).FullName }
$src = Join-Path $PSScriptRoot '../../app/src/main/java/com/iamskorpz/watchioiptv/data/epg'
New-Item -ItemType Directory -Force $Output | Out-Null
$parser = Join-Path $src 'XmlTvParser.kt'
if ($Baseline) {
    $parser = Join-Path $Output 'XmlTvParser.kt'
    git show "${Baseline}:native-android/app/src/main/java/com/iamskorpz/watchioiptv/data/epg/XmlTvParser.kt" | Set-Content $parser
    if ($LASTEXITCODE) { exit $LASTEXITCODE }
}
$jar = Join-Path $Output 'epg.jar'
& $java -cp ($jars -join ';') org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -classpath ($jars -join ';') -d $jar $parser (Join-Path $src 'EpgModels.kt') (Join-Path $PSScriptRoot 'XmlTvBenchmark.kt') (Join-Path $PSScriptRoot 'XmlTvRegression.kt')
if ($LASTEXITCODE) { exit $LASTEXITCODE }
if (-not $Baseline) {
    & $java -cp "$jar;$($jars[1]);$($jars[3]);$($jars[5])" com.iamskorpz.watchioiptv.epgbenchmark.XmlTvRegressionKt
    if ($LASTEXITCODE) { exit $LASTEXITCODE }
}
foreach ($size in $Sizes) {
    & $java -Xms32m -Xmx128m -cp "$jar;$($jars[1]);$($jars[3]);$($jars[5])" com.iamskorpz.watchioiptv.epgbenchmark.XmlTvBenchmarkKt $size
    if ($LASTEXITCODE) { exit $LASTEXITCODE }
}
