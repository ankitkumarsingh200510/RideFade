$ErrorActionPreference = 'Stop'
Push-Location "$PSScriptRoot/.."
try {
    $src = "app/src/main/java/in/ridefade/app"
    $files = (Get-ChildItem tests -Filter *.java -Recurse).FullName
    javac -encoding UTF-8 -d build/checks "$src/RideLogic.java" "$src/Music.java" $files
    if ($LASTEXITCODE) { throw "Compile failed" }
    java -cp build/checks in.ridefade.app.PolicyCheck
    if ($LASTEXITCODE) { throw "Policy tests failed" }
    java -cp build/checks in.ridefade.app.MusicCheck
    if ($LASTEXITCODE) { throw "Audio tests failed" }
} finally { Pop-Location }
