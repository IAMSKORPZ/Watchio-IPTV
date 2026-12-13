param(
    [Parameter(Mandatory)][string]$Fixtures,
    [Parameter(Mandatory)][string]$Output,
    [string]$JavaHome = "$env:USERPROFILE\.jdks\jbr-21.0.11",
    [string]$GradleCache = "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1",
    [switch]$LegacyModel,
    [string]$Heap = '512m',
    [int[]]$Sizes = @(10000, 100000, 250000, 500000)
)
$ErrorActionPreference = 'Stop'
$java = Join-Path $JavaHome 'bin\java.exe'
$dependencies = @(
    'org.jetbrains.kotlin\kotlin-compiler-embeddable\2.2.20',
    'org.jetbrains.kotlin\kotlin-stdlib\2.2.20',
    'org.jetbrains.kotlin\kotlin-reflect',
    'org.jetbrains.kotlinx\kotlinx-coroutines-core-jvm',
    'org.jetbrains\annotations',
    'junit\junit\4.13.2',
    'org.hamcrest\hamcrest-core\1.3'
)
$jars = foreach ($item in $dependencies) {
    (Get-ChildItem (Join-Path $GradleCache $item) -Recurse -Filter *.jar | Select-Object -Last 1).FullName
}
$sqlite = (Get-ChildItem (Join-Path $GradleCache 'org.xerial\sqlite-jdbc\3.41.2.2') -Recurse -Filter *.jar).FullName
$src = Join-Path $PSScriptRoot '..\..\app\src\main\java\com\iamskorpz\watchioiptv\data\library'
New-Item -ItemType Directory -Force $Output | Out-Null
$archive = Join-Path $Output 'compact.jar'
$test = Join-Path $PSScriptRoot '..\..\app\src\test\java\com\iamskorpz\watchioiptv\SearchPostingsTest.kt'
& $java -cp ($jars -join ';') org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -classpath ($jars -join ';') -d $archive (Join-Path $src 'CompactSegment.kt') (Join-Path $PSScriptRoot 'CompactBenchmark.kt') (Join-Path $src '..\..\core\model\Ids.kt') (Join-Path $src '..\..\domain\model\CoreModels.kt') (Join-Path $src 'SearchGeneration.kt') (Join-Path $src 'SearchRelevance.kt') (Join-Path $src 'SearchPostings.kt') $test
if ($LASTEXITCODE) { exit $LASTEXITCODE }
& $java -cp "$archive;$($jars[1]);$($jars[5]);$($jars[6])" org.junit.runner.JUnitCore com.iamskorpz.watchioiptv.SearchPostingsTest
if ($LASTEXITCODE) { exit $LASTEXITCODE }
foreach ($rows in $Sizes) {
    $fixture = Get-ChildItem -LiteralPath $Fixtures -Filter "host-$rows-fts-split-*.sqlite" | Select-Object -First 1
    if (-not $fixture) { throw "Missing $rows-row Phase 1 fixture in $Fixtures" }
    $arguments = @($fixture.FullName, (Join-Path $Output $rows))
    if ($rows -eq 10000) { $arguments += 'verify' }
    elseif ($LegacyModel) { $arguments += 'legacy' }
    & $java "-Xmx$Heap" -XX:NativeMemoryTracking=summary -cp "$archive;$sqlite;$($jars[1])" com.iamskorpz.watchioiptv.data.library.CompactBenchmarkKt @arguments
    if ($LASTEXITCODE) { exit $LASTEXITCODE }
}
