param(
    [Parameter(Mandatory = $true)]
    [ValidateSet('backend', 'frontend', 'all')]
    [string]$Target
)

$ErrorActionPreference = 'Stop'
$frontendRoot = Split-Path -Parent $PSScriptRoot
$projectRoot = Split-Path -Parent $frontendRoot
$outputDir = Join-Path $projectRoot 'build\libs'
$buildBackend = $Target -in @('backend', 'all')
$buildFrontend = $Target -in @('frontend', 'all')
$stageId = [guid]::NewGuid().ToString('N')
$stagedBackend = Join-Path $outputDir ".app-next-$stageId.tmp"
$stagedFrontend = Join-Path $outputDir ".frontend-next-$stageId.tmp"

try {
    New-Item -ItemType Directory -Force -Path $outputDir | Out-Null

    if ($buildBackend) {
        Push-Location $projectRoot
        try {
            & .\gradlew.bat bootJar
            if ($LASTEXITCODE -ne 0) {
                throw 'Backend build failed. Do not deploy existing files.'
            }
        }
        finally {
            Pop-Location
        }
        $jar = Join-Path $outputDir 'app-0.0.1-SNAPSHOT.jar'
        Get-Item -LiteralPath $jar | Out-Null
        Copy-Item -LiteralPath $jar -Destination $stagedBackend
    }

    if ($buildFrontend) {
        Push-Location $frontendRoot
        try {
            & npm.cmd run build
            if ($LASTEXITCODE -ne 0) {
                throw 'Frontend build failed. Do not deploy existing files.'
            }
        }
        finally {
            Pop-Location
        }
        $dist = Join-Path $frontendRoot 'dist'
        Get-Item -LiteralPath (Join-Path $dist 'index.html') | Out-Null
        & tar.exe -czf $stagedFrontend -C $dist .
        if ($LASTEXITCODE -ne 0) {
            throw 'Frontend archive creation failed. Do not deploy existing files.'
        }
        & tar.exe -tzf $stagedFrontend | Out-Null
        if ($LASTEXITCODE -ne 0) {
            throw 'Frontend archive verification failed. Do not deploy existing files.'
        }
    }

    if ($buildBackend) {
        $backendOutput = Join-Path $outputDir 'app-next.jar'
        Move-Item -LiteralPath $stagedBackend -Destination $backendOutput -Force
        $backendHash = Get-FileHash -Algorithm SHA256 -LiteralPath $backendOutput
        Write-Host "Backend file: $backendOutput"
        Write-Host "SHA-256: $($backendHash.Hash)"
    }
    if ($buildFrontend) {
        $frontendOutput = Join-Path $outputDir 'frontend-next.tar.gz'
        Move-Item -LiteralPath $stagedFrontend -Destination $frontendOutput -Force
        $frontendHash = Get-FileHash -Algorithm SHA256 -LiteralPath $frontendOutput
        Write-Host "Frontend file: $frontendOutput"
        Write-Host "SHA-256: $($frontendHash.Hash)"
    }

    Write-Host 'Deployment build completed. Compare the SHA-256 after transfer.'
}
finally {
    foreach ($stagedFile in @($stagedBackend, $stagedFrontend)) {
        if (Test-Path -LiteralPath $stagedFile) {
            Remove-Item -LiteralPath $stagedFile -Force
        }
    }
}
