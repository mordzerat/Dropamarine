param(
    [string]$Game = 'C:\Program Files (x86)\Fractal Softworks\Starsector',
    [string]$Jdk = 'C:\Program Files\Java\jdk-17',
    [switch]$Test,
    [switch]$Benchmark,
    [switch]$Package
)
$ErrorActionPreference = 'Stop'
$meta = Get-Content -Raw "$PSScriptRoot\mod_info.json" | ConvertFrom-Json
$graphics = (Get-Content -Raw "$PSScriptRoot\data\config\settings.json" | ConvertFrom-Json).graphics.dropamarine
foreach ($asset in $graphics.psobject.Properties.Value) {
    $base = if ($asset.StartsWith('graphics/dropamarine/')) { $PSScriptRoot } else { "$Game\starsector-core" }
    if (!(Test-Path -LiteralPath (Join-Path $base $asset) -PathType Leaf)) { throw "Missing sprite $asset" }
}
$core = "$Game\starsector-core\*"
$nex = "$Game\mods\Nexerelin\jars\ExerelinCore.jar"
$work = "$PSScriptRoot\build\$(New-Guid)"
$classes = "$work\classes"
$stage = "$work\Dropamarine"
New-Item -ItemType Directory -Path $classes,"$stage\jars" | Out-Null
# Use small test doubles for standalone compilation and for isolated campaign
# tests. Neither their classes nor the installed Nexerelin JAR go into the mod.
$mockNex = "$work\mockNex"
if ($Test -or $Package -or $Benchmark -or ![IO.File]::Exists($nex)) {
    $api = Get-ChildItem "$PSScriptRoot\tests\nex" -Filter *.java
    & "$Jdk\bin\javac.exe" --release 17 -proc:none -encoding UTF-8 -classpath $core -d $mockNex $api.FullName
    if ($LASTEXITCODE) { throw 'Nexerelin test double compilation failed' }
}
$nexApi = $nex
if (![IO.File]::Exists($nex)) {
    Write-Warning 'ExerelinCore.jar unavailable. Using compile-only Nexerelin signatures.'
    $nexApi = $mockNex
}
$files = Get-ChildItem "$PSScriptRoot\src" -Recurse -Filter *.java
& "$Jdk\bin\javac.exe" --release 17 -encoding UTF-8 -proc:none -sourcepath "$PSScriptRoot\src" -classpath "$core;$nexApi" -d $classes $files.FullName
if ($LASTEXITCODE) { throw 'Compilation failed' }
$jar = Join-Path $stage $meta.jars[0]
& "$Jdk\bin\jar.exe" --create --file $jar -C $classes .
if ($LASTEXITCODE) { throw 'JAR creation failed' }
if ($Test -or $Package -or $Benchmark) {
    $tests = Get-ChildItem "$PSScriptRoot\tests" -Filter *.java
    & "$Jdk\bin\javac.exe" --release 17 -proc:none -encoding UTF-8 -classpath "$jar;$core;$mockNex" -d "$work\tests" $tests.FullName
    if ($LASTEXITCODE) { throw 'Test compilation failed' }
    & "$Jdk\bin\java.exe" -classpath "$work\tests;$jar;$core" SmokeTest $meta.modPlugin
    if ($LASTEXITCODE) { throw 'Plugin smoke test failed' }
    foreach ($testName in 'NexCampaignTest','RaidEntryTest','RaidCampaignTest') {
        & "$Jdk\bin\java.exe" -ea '-Djava.awt.headless=true' -classpath "$work\tests;$jar;$core;$mockNex" "dropamarine.$testName"
        if ($LASTEXITCODE) { throw "$testName failed" }
    }
    foreach ($testName in 'InterfaceFontTest','FleetReadoutTest','FleetSupportTest','SupportSalvoTest','OrbitalImpactTest','CommanderTest','ArmorAssaultTest','ExtractionPlanTest','DefenseMemoryTest','OrbitalResponseTest','InteriorTest','CommandTest','SquadTest','ConquestTest','CampaignTest','OwnershipTest','DropshipTest','NexTest','RaidBattleTest','WithdrawalTest','RaidResolutionTest','TerrainTest','FlankTest','AmbushTest','InterceptionTest','TacticsTest','ArmorFormationTest','ArmorSpacingTest','PanelTest','ReinforcementTest','BattleTest','MotionTest','PropTest','WeaponTest','MovementQualityTest','OrdnanceTest','ArmorDroneTest','UnitAnimationTest','FireEffectsTest') {
        & "$Jdk\bin\java.exe" -ea '-Djava.awt.headless=true' "-Ddropamarine.core=$Game\starsector-core" -classpath "$work\tests;$jar;$core" "dropamarine.$testName" "$PSScriptRoot"
        if ($LASTEXITCODE) { throw "$testName failed" }
    }
    if ([IO.File]::Exists($nex)) {
        & "$Jdk\bin\java.exe" -ea -classpath "$work\tests;$jar;$core;$nex" dropamarine.NexTest installed
        if ($LASTEXITCODE) { throw 'Installed Nexerelin API check failed' }
    }
}
if ($Benchmark) {
    Push-Location $PSScriptRoot
    try {
        & "$Jdk\bin\java.exe" "-Djava.library.path=$Game\starsector-core\native\windows" -ea -classpath "$work\tests;$jar;$core" dropamarine.RenderTest "$Game\starsector-core"
        if ($LASTEXITCODE) { throw 'OpenGL benchmark failed' }
    } finally { Pop-Location }
}
New-Item -Type Directory -Force "$PSScriptRoot\jars" | Out-Null
Copy-Item -LiteralPath $jar -Destination "$PSScriptRoot\jars"
if ($Package) {
    # The ZIP carries its complete source, including the build script, as the AGPL requires.
    foreach ($name in 'mod_info.json','README.md','LICENSE','NOTICE.md','CONTRIBUTING.md','CONTRIBUTOR-AGREEMENT.md','CONTRIBUTORS.md','build.ps1','docs','src','tests','tools','data','graphics','sounds') {
        $source = Join-Path $PSScriptRoot $name
        if (Test-Path $source) { Copy-Item -LiteralPath $source -Destination $stage -Recurse }
    }
    Get-ChildItem -LiteralPath $stage -Directory -Recurse -Filter __pycache__ | Remove-Item -Recurse -Force
    New-Item -Type Directory -Force "$PSScriptRoot\release" | Out-Null
    $zip = "$PSScriptRoot\release\Dropamarine-$($meta.version).zip"
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $candidate = Join-Path $work 'package.zip'
    [IO.Compression.ZipFile]::CreateFromDirectory($stage, $candidate, [IO.Compression.CompressionLevel]::Optimal, $true)
    $archive = [IO.Compression.ZipFile]::OpenRead($candidate)
    try {
        $required = @('mod_info.json','README.md','LICENSE','NOTICE.md','build.ps1','docs/GUIDE.md','docs/battle.png','data/config/settings.json','data/config/sounds.json','sounds/dropamarine/blast_1.ogg','data/campaign/rules.csv',
            'graphics/dropamarine/atlas.png','graphics/dropamarine/port.png','graphics/dropamarine/forces.png','graphics/dropamarine/colony.png','graphics/dropamarine/decks.png','graphics/dropamarine/armor.png','graphics/dropamarine/blast.png','graphics/dropamarine/strider.png','graphics/dropamarine/colossus.png','graphics/dropamarine/torsos.png','graphics/dropamarine/props.png','graphics/dropamarine/yard.png','graphics/dropamarine/lander.png',$meta.jars[0])
        foreach ($file in $required) {
            if (!$archive.GetEntry("Dropamarine/$file")) { throw "Missing $file" }
        }
        $packed = Get-ChildItem -LiteralPath $stage -File -Recurse
        if ($packed.Count -ne $archive.Entries.Count) { throw 'Unexpected package contents' }
        foreach ($file in $packed) {
            $name = $file.FullName.Substring($work.Length+1).Replace('\','/')
            $stream = $archive.GetEntry($name).Open()
            try { $hash = (Get-FileHash -Algorithm SHA256 -InputStream $stream).Hash }
            finally { $stream.Dispose() }
            if ($hash -ne (Get-FileHash -LiteralPath $file.FullName).Hash) { throw "Corrupt file $name" }
        }
    } finally { $archive.Dispose() }
    Copy-Item -LiteralPath $candidate -Destination $zip -Force
    $digest = (Get-FileHash -LiteralPath $zip).Hash.ToLowerInvariant()
    "$digest  $([IO.Path]::GetFileName($zip))" | Set-Content -LiteralPath "$zip.sha256" -Encoding ascii
    Write-Output "Verified $($packed.Count) files. SHA-256 $digest"
    Write-Output $zip
}
