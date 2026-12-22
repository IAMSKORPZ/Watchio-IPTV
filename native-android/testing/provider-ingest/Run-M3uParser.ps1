param([Parameter(Mandatory)][string]$Output)
$ErrorActionPreference = 'Stop'
$java = "$env:USERPROFILE\.jdks\jbr-21.0.11\bin\java.exe"
$cache = "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1"
$deps = @('org.jetbrains.kotlin\kotlin-compiler-embeddable\2.2.20','org.jetbrains.kotlin\kotlin-stdlib\2.2.20','org.jetbrains.kotlin\kotlin-reflect','org.jetbrains.kotlinx\kotlinx-coroutines-core-jvm','org.jetbrains\annotations')
$jars = foreach ($dep in $deps) { (Get-ChildItem (Join-Path $cache $dep) -Recurse -Filter *.jar | Select-Object -Last 1).FullName }
$src = Join-Path $PSScriptRoot '..\..\app\src\main\java\com\iamskorpz\watchioiptv'
New-Item -ItemType Directory -Force $Output | Out-Null
$jar = Join-Path $Output 'provider.jar'
& $java -cp ($jars -join ';') org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -classpath ($jars -join ';') -d $jar (Join-Path $src 'core\model\Ids.kt') (Join-Path $src 'domain\model\CoreModels.kt') (Join-Path $src 'data\m3u\M3uModels.kt') (Join-Path $src 'data\m3u\M3uParser.kt') (Join-Path $PSScriptRoot 'M3uParsingBenchmark.kt')
if ($LASTEXITCODE) { exit $LASTEXITCODE }
& $java -Xms32m -Xmx256m -cp "$jar;$($jars[1]);$($jars[3])" com.iamskorpz.watchioiptv.providerbenchmark.M3uParsingBenchmarkKt
exit $LASTEXITCODE
