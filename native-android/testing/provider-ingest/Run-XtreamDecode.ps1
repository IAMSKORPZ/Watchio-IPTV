param([Parameter(Mandatory)][string]$Output)
$ErrorActionPreference = 'Stop'
$java = "$env:USERPROFILE\.jdks\jbr-21.0.11\bin\java.exe"
$cache = "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1"
$compilerDeps = @('org.jetbrains.kotlin\kotlin-compiler-embeddable\2.2.20','org.jetbrains.kotlin\kotlin-stdlib\2.2.20','org.jetbrains.kotlin\kotlin-reflect','org.jetbrains.kotlinx\kotlinx-coroutines-core-jvm\1.10.2','org.jetbrains\annotations')
$runtimeDeps = @('org.jetbrains.kotlin\kotlin-stdlib\2.2.20','org.jetbrains.kotlinx\kotlinx-coroutines-core-jvm\1.10.2','org.jetbrains.kotlinx\kotlinx-serialization-json-jvm\1.9.0','org.jetbrains.kotlinx\kotlinx-serialization-core-jvm\1.9.0','com.squareup.okhttp3\okhttp\4.12.0','com.squareup.okio\okio-jvm\3.9.0','com.squareup.retrofit2\retrofit\2.11.0')
function Find-Jar([string]$Id) { (Get-ChildItem (Join-Path $cache $Id) -Recurse -Filter *.jar | Select-Object -Last 1).FullName }
$compiler = ($compilerDeps | ForEach-Object { Find-Jar $_ }) -join ';'
$runtime = ($runtimeDeps | ForEach-Object { Find-Jar $_ }) -join ';'
$plugin = Find-Jar 'org.jetbrains.kotlin\kotlin-serialization-compiler-plugin-embeddable\2.2.20'
$src = Join-Path $PSScriptRoot '..\..\app\src\main\java\com\iamskorpz\watchioiptv'
New-Item -ItemType Directory -Force $Output | Out-Null
$jar = Join-Path $Output 'xtream.jar'
& $java -cp $compiler org.jetbrains.kotlin.cli.jvm.K2JVMCompiler "-Xplugin=$plugin" -no-stdlib -no-reflect -classpath $runtime -d $jar (Join-Path $src 'core\network\ProviderResponse.kt') (Join-Path $src 'data\xtream\XtreamDtos.kt') (Join-Path $src 'data\xtream\XtreamFlexibleTypes.kt') (Join-Path $src 'data\xtream\XtreamCatalogueReader.kt') (Join-Path $PSScriptRoot 'XtreamDecodeBenchmark.kt')
if ($LASTEXITCODE) { exit $LASTEXITCODE }
& $java -Xms32m -Xmx512m -cp "$jar;$runtime" com.iamskorpz.watchioiptv.providerbenchmark.XtreamDecodeBenchmarkKt
exit $LASTEXITCODE
