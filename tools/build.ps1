#requires -Version 5.1

[CmdletBinding()]
param(
    [ValidateSet('gmld', 'ymondf-next', 'all')]
    [string]$Project = 'all',

    [switch]$Package,

    [switch]$Clean
)

$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $PSScriptRoot
$Tools = Join-Path $Root 'tools'
$Tmp = Join-Path $Root '.tmp'
New-Item -ItemType Directory -Force -Path $Tmp | Out-Null

function Write-Step([string]$Message) {
    Write-Host "==> $Message" -ForegroundColor Cyan
}

function Get-GradleProps([string]$ProjectDir) {
    $props = @{}
    $file = Join-Path $ProjectDir 'gradle.properties'
    foreach ($line in Get-Content -LiteralPath $file) {
        if ($line -match '^\s*([A-Za-z0-9_.]+)\s*=\s*(.*?)\s*$') {
            $props[$matches[1]] = $matches[2]
        }
    }
    return $props
}

function Get-Jars([string[]]$Globs) {
    $jars = [System.Collections.Generic.List[string]]::new()
    foreach ($glob in $Globs) {
        Get-ChildItem -Path (Join-Path $Root $glob) -Filter *.jar -Recurse -File |
            Sort-Object FullName |
            ForEach-Object { $jars.Add($_.FullName) }
    }
    return $jars | Select-Object -Unique
}

function New-ArgFile([string]$Path, [string[]]$Lines) {
    [System.IO.File]::WriteAllLines($Path, $Lines, [System.Text.UTF8Encoding]::new($false))
}

function Compile-Stubs {
    $stubOut = Join-Path $Tmp 'stubs'
    if ($Clean -and (Test-Path $stubOut)) {
        Remove-Item -Recurse -Force $stubOut
    }
    # Always recompile the API stubs: the annotation retention of the stubs is
    # load-bearing (Mixin reads @Mixin as a CLASS-retention / invisible annotation),
    # and a stale cached stub silently produced a client-crashing gmld jar.
    if (Test-Path $stubOut) {
        Remove-Item -Recurse -Force $stubOut
    }
    New-Item -ItemType Directory -Force $stubOut | Out-Null
    $sources = @()
    $sources += Get-ChildItem (Join-Path $Tools 'mixin-stubs') -Filter *.java -Recurse -File | ForEach-Object FullName
    $sources += Get-ChildItem (Join-Path $Tools 'jcodec-stubs') -Filter *.java -Recurse -File | ForEach-Object FullName
    $argFile = Join-Path $Tmp 'stub-sources.txt'
    New-ArgFile $argFile $sources
    Write-Step "Compiling API stubs ($($sources.Count) files)"
    & javac -encoding UTF-8 -proc:none -d $stubOut "@$argFile"
    if ($LASTEXITCODE -ne 0) { throw "Stub compilation failed (exit $LASTEXITCODE)" }
    return $stubOut
}

function Compile-Project {
    param(
        [string]$Name,
        [string]$ProjectDir,
        [string[]]$ClasspathJars,
        [string]$StubDir,
        [string]$OutputDir
    )

    if ($Clean -and (Test-Path $OutputDir)) {
        Remove-Item -Recurse -Force $OutputDir
    }
    New-Item -ItemType Directory -Force $OutputDir | Out-Null

    $sourceDirs = @(Join-Path $ProjectDir 'src\main\java')
    $sources = @()
    foreach ($dir in $sourceDirs) {
        $sources += Get-ChildItem $dir -Filter *.java -Recurse -File | ForEach-Object FullName
    }
    if ($sources.Count -eq 0) { throw "No Java sources found for $Name" }
    $sources = $sources | Sort-Object

    $cp = @($StubDir) + $ClasspathJars
    $cpFile = Join-Path $Tmp "$Name-cp.txt"
    $srcFile = Join-Path $Tmp "$Name-srcs.txt"
    New-ArgFile $cpFile @(($cp -join ';'))
    New-ArgFile $srcFile $sources

    Write-Step "Compiling $Name ($($sources.Count) sources)"
    $errLog = Join-Path $Tmp "$Name-javac.err"
    $previousPreference = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    & javac -encoding UTF-8 -proc:none -Xlint:none -nowarn -Xmaxerrs 60 -d $OutputDir -cp "@$cpFile" "@$srcFile" 2> $errLog | Out-Host
    $exitCode = $LASTEXITCODE
    $ErrorActionPreference = $previousPreference
    if ($exitCode -ne 0) {
        if (Test-Path $errLog) { Get-Content $errLog | Write-Host -ForegroundColor Red }
        throw "$Name compilation failed (exit $exitCode), see $errLog"
    }
    $count = (Get-ChildItem $OutputDir -Filter *.class -Recurse -File).Count
    Write-Step "$Name compiled: $count classes"
}

function Expand-ModToml([string]$Source, [string]$Target, [hashtable]$Props) {
    $text = Get-Content -LiteralPath $Source -Raw
    foreach ($key in $Props.Keys) {
        $text = $text.Replace('${' + $key + '}', $Props[$key])
    }
    [System.IO.File]::WriteAllText($Target, $text, [System.Text.UTF8Encoding]::new($false))
}

function Copy-Resources([string]$SourceDir, [string]$DestinationDir, [hashtable]$Props) {
    if (-not (Test-Path $SourceDir)) { return }
    New-Item -ItemType Directory -Force $DestinationDir | Out-Null
    Copy-Item -Path (Join-Path $SourceDir '*') -Destination $DestinationDir -Recurse -Force
    $manifest = Join-Path $DestinationDir 'META-INF\neoforge.mods.toml'
    if (Test-Path $manifest) {
        Expand-ModToml $manifest $manifest $Props
    }
}

function New-Manifest([string]$Path, [hashtable]$Props) {
    $lines = @(
        'Manifest-Version: 1.0',
        "Specification-Title: $($Props['mod_id'])",
        "Specification-Vendor: $($Props['mod_authors'])",
        'Specification-Version: 1',
        "Implementation-Title: $($Props['mod_name'])",
        "Implementation-Version: $($Props['mod_version'])",
        "Implementation-Vendor: $($Props['mod_authors'])"
    )
    [System.IO.File]::WriteAllText($Path, ($lines -join "`r`n") + "`r`n", [System.Text.UTF8Encoding]::new($false))
}

function Package-Project {
    param(
        [string]$ProjectDir,
        [hashtable]$Props,
        [string]$ClassesDir,
        [string]$OutputDir
    )
    $archivesName = if ($Props['mod_id']) { $Props['mod_id'] } else { Split-Path -Leaf $ProjectDir }
    $jarName = "$archivesName-$($Props['mod_version']).jar"
    New-Item -ItemType Directory -Force $OutputDir | Out-Null
    $stage = Join-Path $Tmp "package-$archivesName"
    if (Test-Path $stage) { Remove-Item -Recurse -Force $stage }
    New-Item -ItemType Directory -Force $stage | Out-Null

    Copy-Item -Path (Join-Path $ClassesDir '*') -Destination $stage -Recurse -Force
    $resources = Join-Path $ProjectDir 'src\main\resources'
    Copy-Resources $resources $stage $Props

    $manifest = Join-Path $Tmp "manifest-$archivesName.mf"
    New-Manifest $manifest $Props
    $jarPath = Join-Path $OutputDir $jarName
    if (Test-Path $jarPath) { Remove-Item -Force $jarPath }
    Write-Step "Packaging $jarName"
    & jar --create --file $jarPath --manifest $manifest -C $stage .
    if ($LASTEXITCODE -ne 0) { throw "Packaging failed for $archivesName (exit $LASTEXITCODE)" }
    $size = [math]::Round((Get-Item $jarPath).Length / 1MB, 2)
    Write-Host "    $jarPath ($size MB)" -ForegroundColor Green
}

function Build-MinecraftAtJar {
    $merged = Join-Path $Tools 'libs\mc\neoforge-21.1.219-minecraft-merged.jar'
    $atFiles = @(
        (Join-Path $Root 'gmld\src\main\resources\META-INF\accesstransformer.cfg'),
        (Join-Path $Root 'ymondf-next\src\main\resources\META-INF\accesstransformer.cfg')
    ) | Where-Object { Test-Path $_ }
    if ($atFiles.Count -eq 0) {
        return $merged
    }
    $combined = Join-Path $Tmp 'at-combined.cfg'
    $text = ($atFiles | ForEach-Object { Get-Content -LiteralPath $_ -Raw }) -join "`r`n"
    [System.IO.File]::WriteAllText($combined, $text, [System.Text.UTF8Encoding]::new($false))

    $patched = Join-Path $Tmp 'mc-at.jar'
    if ((Test-Path $patched) -and
        ((Get-Item $patched).LastWriteTimeUtc -gt (Get-Item $combined).LastWriteTimeUtc) -and
        ((Get-Item $patched).LastWriteTimeUtc -gt (Get-Item $merged).LastWriteTimeUtc)) {
        Write-Step 'Minecraft access-transformer jar is up to date'
        return $patched
    }

    $toolOut = Join-Path $Tmp 'at-tool'
    $toolClass = Join-Path $toolOut 'ApplyAT.class'
    $asm = Join-Path $Tools 'libs\extra\asm-9.7.jar'
    if (-not (Test-Path $toolClass)) {
        New-Item -ItemType Directory -Force $toolOut | Out-Null
        Write-Step 'Compiling access-transformer tool'
        & javac -encoding UTF-8 -cp $asm -d $toolOut (Join-Path $Tools 'at\ApplyAT.java') | Out-Host
        if ($LASTEXITCODE -ne 0) { throw 'ApplyAT compilation failed' }
    }
    Write-Step 'Applying access transformers to the Minecraft jar'
    & java -cp "$asm;$toolOut" ApplyAT $merged $patched $combined | Out-Host
    if ($LASTEXITCODE -ne 0) { throw 'Access transformer application failed' }
    return $patched
}

$mcJars = Get-Jars @('tools/libs/mc', 'tools/libs/loader', 'tools/libs/extra')
$mcMerged = $mcJars | Where-Object { $_ -like '*minecraft-merged.jar' }
$mcJars = @($mcJars | Where-Object { $_ -notlike '*minecraft-merged.jar' })
$mcAtJar = Build-MinecraftAtJar | Select-Object -Last 1
if (-not (Test-Path $mcAtJar)) { throw "Patched Minecraft jar not produced: $mcAtJar" }
$mcJars = @($mcAtJar) + $mcJars
Write-Step "Base classpath: $($mcJars.Count) Minecraft/NeoForge jars"
$stubDir = Compile-Stubs

if ($Project -in @('gmld', 'all')) {
    $dir = Join-Path $Root 'gmld'
    $props = Get-GradleProps $dir
    $classes = Join-Path $dir 'build\classes\java\main'
    Compile-Project -Name 'gmld' -ProjectDir $dir -ClasspathJars $mcJars -StubDir $stubDir -OutputDir $classes
    if ($Package) {
        Package-Project -ProjectDir $dir -Props $props -ClassesDir $classes -OutputDir (Join-Path $dir 'build\libs')
    }
}

if ($Project -in @('ymondf-next', 'all')) {
    $dir = Join-Path $Root 'ymondf-next'
    $props = Get-GradleProps $dir

    $deps = @()
    $gmldClasses = Join-Path $Root 'gmld\build\classes\java\main'
    if (Test-Path $gmldClasses) {
        $deps += $gmldClasses
    } else {
        $deps += (Join-Path $Root 'ymondf-next\libs\gmld-1.0.0.jar')
    }
    Get-ChildItem (Join-Path $Root 'ymondf-next\libs') -Filter '*.jar' -File |
        Where-Object { $_.Name -notlike 'gmld-*' -and $_.Name -notlike 'ymondf*' } |
        ForEach-Object { $deps += $_.FullName }

    $classes = Join-Path $dir 'build\classes\java\main'
    Compile-Project -Name 'ymondf-next' -ProjectDir $dir -ClasspathJars ($mcJars + $deps) -StubDir $stubDir -OutputDir $classes
    if ($Package) {
        Package-Project -ProjectDir $dir -Props $props -ClassesDir $classes -OutputDir (Join-Path $dir 'build\libs')
    }
}

Write-Step 'Done'
