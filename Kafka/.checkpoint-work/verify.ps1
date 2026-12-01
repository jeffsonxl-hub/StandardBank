param([switch]$Installed)
$ErrorActionPreference = 'Stop'
$taskDir = $PSScriptRoot
$projectDir = 'C:\Workspace\渣打银行\study_project\SpringDemo'
$baseClasspath = (Get-Content -LiteralPath (Join-Path $projectDir 'target/codegen-test-classpath.txt') -Raw).Trim().Replace('C:\Users\CodexSandboxOffline', 'C:\Users\Administrator')
$redisJars = Get-ChildItem -LiteralPath 'C:\Users\Administrator\.m2\repository\org\springframework\data','C:\Users\Administrator\.m2\repository\io\lettuce' -Recurse -Filter '*.jar' | Where-Object { $_.Name -notmatch '-sources|-javadoc' } | Select-Object -ExpandProperty FullName
$classpath = $baseClasspath + ';' + ($redisJars -join ';')
$classes = New-Item -ItemType Directory -Force -Path (Join-Path $taskDir 'classes')
$mainDir = Join-Path $taskDir 'main'
$testDir = Join-Path $taskDir 'test'
if ($Installed) {
    $mainDir = Join-Path $projectDir 'src/main/java/com/kuiliu/kafka/checkpoint'
    $testDir = Join-Path $projectDir 'src/test/java/com/kuiliu/kafka/checkpoint'
}
$sourceFiles = @(Get-ChildItem -LiteralPath $mainDir,$testDir -Filter '*.java' | Select-Object -ExpandProperty FullName)
if ($Installed) { $sourceFiles += Join-Path $taskDir 'test/RunChecks.java' }
& javac -encoding UTF-8 -cp $classpath -d $classes.FullName $sourceFiles
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& java '-Dfile.encoding=UTF-8' -cp ($classes.FullName + ';' + $classpath) com.kuiliu.kafka.checkpoint.RunChecks
exit $LASTEXITCODE
