# --------------------------------------------------------------------------
# Gurux Ltd
#
# Copyright (c) Gurux Ltd.
#
# This file is part of Gurux Device Framework.
#
# Commit: $Format:%H$
# Date:   $Format:%cI$
#
# This software is available under either of the following licenses:
#
# 1. GNU General Public License, version 2 only (GPL-2.0-only).
#    See the LICENSE file included with this distribution.
#
# 2. A commercial license granted by Gurux Ltd under a separate written
#    agreement. Use under this option requires a valid commercial license
#    and is governed by the terms of that agreement.
#
# If you have not obtained a commercial license from Gurux Ltd,
# use of this software is governed by GPL-2.0-only.
#
# Commercial licensing: https://www.gurux.fi/
#
# SPDX-License-Identifier: GPL-2.0-only OR LicenseRef-Gurux-Commercial
# --------------------------------------------------------------------------

<#
.SYNOPSIS
Tests workflow reservations with local Git and a mock Maven Central response.
.DESCRIPTION
Extracts the exact workflow step, uses temporary local bare repositories, and
replaces curl with a fixture. No remote repository or publication is contacted.
#>
[CmdletBinding()]
param()
$ErrorActionPreference = 'Stop'
$repository = (Resolve-Path (Join-Path $PSScriptRoot '../..')).ProviderPath
$testRoot = Join-Path ([IO.Path]::GetTempPath()) ('gurux-publish-tests-' + [guid]::NewGuid().ToString('N'))
$remote = Join-Path $testRoot 'remote.git'
$seed = Join-Path $testRoot 'seed'
$mockBin = Join-Path $testRoot 'bin'
$utf8 = [Text.UTF8Encoding]::new($false)
$environment = @{}
foreach ($name in @('GITHUB_WORKSPACE','RUNNER_TEMP','PUSH_SHA','GITHUB_OUTPUT','REPOSITORY_ROOT','ARTIFACT_ID','MOCK_CENTRAL_VERSION','MOCK_CENTRAL_STATUS','MOCK_BIN','PATH')) {
    $environment[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
}
$bash = (Get-Command bash -ErrorAction SilentlyContinue).Source
if ($IsWindows) {
    $bash = Join-Path (Split-Path (Split-Path (Get-Command git).Source)) 'bin/bash.exe'
}
if (-not $bash -or -not (Test-Path -LiteralPath $bash)) {
    throw 'Bash is required; on Windows install Git for Windows.'
}

function Invoke-TestGit {
    <# Runs Git in a fixture and returns output, failing on a nonzero exit code. #>
    param([string] $Directory, [string[]] $GitArgs)
    $output = & git -C $Directory @GitArgs 2>&1
    if ($LASTEXITCODE -ne 0) {
        throw ($output | Out-String)
    }
    return ($output | Out-String).Trim()
}

function Convert-TestPath {
    <# Converts fixture paths for Bash without constructing shell commands. #>
    param([string] $Path)
    $result = $Path.Replace('\', '/')
    if ($IsWindows -and $result -match '^([A-Za-z]):/(.*)$') {
        return '/' + $Matches[1].ToLowerInvariant() + '/' + $Matches[2]
    }
    return $result
}

function Invoke-Reservation {
    <# Runs a simulated push job and verifies its original source checkout is unchanged. #>
    param([string] $Sha, [string] $Label, [switch] $ExpectFailure)
    $checkout = Join-Path $testRoot $Label
    Invoke-TestGit $testRoot @('clone','--quiet',$remote,$checkout) | Out-Null
    Invoke-TestGit $checkout @('checkout','--detach',$Sha) | Out-Null
    $before = [IO.File]::ReadAllText((Join-Path $checkout 'pom.xml'))
    $runner = Join-Path $testRoot ($Label + '-temp')
    New-Item -ItemType Directory -Path $runner | Out-Null
    $outputPath = Join-Path $runner 'output.txt'
    $env:GITHUB_WORKSPACE = Convert-TestPath $checkout
    $env:RUNNER_TEMP = Convert-TestPath $runner
    $env:PUSH_SHA = $Sha
    $env:GITHUB_OUTPUT = Convert-TestPath $outputPath
    $env:REPOSITORY_ROOT = 'org/gurux/gurux.common'
    $env:ARTIFACT_ID = 'gurux.common'
    Push-Location $checkout
    try {
        & $bash --noprofile --norc (Convert-TestPath $shellPath) *> (Join-Path $testRoot ($Label + '.log'))
        $code = $LASTEXITCODE
    } finally {
        Pop-Location
    }
    if ($before -cne [IO.File]::ReadAllText((Join-Path $checkout 'pom.xml')) -or $Sha -cne (Invoke-TestGit $checkout @('rev-parse','HEAD'))) {
        throw 'Reservation changed the source commit or source POM.'
    }
    if ($ExpectFailure) {
        if ($code -eq 0) {
            throw 'Expected reservation failure.'
        }
        return
    }
    if ($code -ne 0) {
        throw [IO.File]::ReadAllText((Join-Path $testRoot ($Label + '.log')))
    }
    $line = Get-Content -LiteralPath $outputPath | Where-Object { $_ -match '^version=' }
    return $line.Substring(8).Trim()
}

function New-UserPush {
    <# Pushes a real fixture change and returns the event's source commit SHA. #>
    param([string] $Name)
    Invoke-TestGit $seed @('pull','--ff-only','origin','master') | Out-Null
    [IO.File]::WriteAllText((Join-Path $seed ($Name + '.txt')), $Name, $utf8)
    Invoke-TestGit $seed @('add','--',($Name + '.txt')) | Out-Null
    Invoke-TestGit $seed @('commit','-m',$Name) | Out-Null
    Invoke-TestGit $seed @('push','origin','HEAD:master') | Out-Null
    return Invoke-TestGit $seed @('rev-parse','HEAD')
}

try {
    New-Item -ItemType Directory -Force $testRoot,$seed,$mockBin | Out-Null
    Invoke-TestGit $testRoot @('init','--bare','--initial-branch=master',$remote) | Out-Null
    Invoke-TestGit $seed @('init','--initial-branch=master') | Out-Null
    Invoke-TestGit $seed @('config','user.name','Local publication test') | Out-Null
    Invoke-TestGit $seed @('config','user.email','publication-test@example.invalid') | Out-Null
    Invoke-TestGit $seed @('remote','add','origin',$remote) | Out-Null
    New-Item -ItemType Directory -Force (Join-Path $seed '.github/scripts') | Out-Null
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'bump-pom-version.ps1') -Destination (Join-Path $seed '.github/scripts/bump-pom-version.ps1')
    [IO.File]::WriteAllText((Join-Path $seed 'pom.xml'),'<project><version>2.0.1-SNAPSHOT</version></project>',$utf8)
    Invoke-TestGit $seed @('add','.') | Out-Null
    Invoke-TestGit $seed @('commit','-m','Initial source') | Out-Null
    Invoke-TestGit $seed @('push','origin','HEAD:master') | Out-Null
    $first = Invoke-TestGit $seed @('rev-parse','HEAD')
    $workflow = [IO.File]::ReadAllText((Join-Path $repository '.github/workflows/bump-version.yml'))
    $block = [regex]::Match($workflow,'(?s)      - name: Reserve a unique release version on master.*?        run: \|\r?\n(?<body>.*?)(?=      - name:|\z)')
    if (-not $block.Success) {
        throw 'Reservation step was not found in the workflow.'
    }
    $shellPath = Join-Path $testRoot 'reserve.sh'
    $shell = [regex]::Replace($block.Groups['body'].Value,'(?m)^          ','').Replace("`r`n","`n")
        $shell = 'export PATH="$MOCK_BIN:$PATH"' + "`n" + '[[ "$(command -v curl)" == "$MOCK_BIN/curl" ]] || { echo "Missing curl fixture" >&2; exit 1; }' + "`n" + $shell
    [IO.File]::WriteAllText($shellPath,$shell,$utf8)
    $curlStub = @('#!/bin/bash','url="${!#}"','if [[ -n "${MOCK_CENTRAL_STATUS:-}" ]]; then','  printf ''%s'' "$MOCK_CENTRAL_STATUS"','elif [[ -n "${MOCK_CENTRAL_VERSION:-}" && "$url" == *"-$MOCK_CENTRAL_VERSION.pom" ]]; then','  printf ''200''','else','  printf ''404''','fi') -join "`n"
    $stubPath = Join-Path $mockBin 'curl'
    [IO.File]::WriteAllText($stubPath,$curlStub + "`n",$utf8)
    & $bash -c 'chmod +x "$1"' -- (Convert-TestPath $stubPath)
    if ($LASTEXITCODE -ne 0) {
        throw 'Unable to enable the curl fixture.'
    }
    $env:PATH = $mockBin + [IO.Path]::PathSeparator + $env:PATH
    $env:MOCK_BIN = Convert-TestPath $mockBin
    $env:MOCK_CENTRAL_VERSION = ''
    $env:MOCK_CENTRAL_STATUS = ''
    if ((Invoke-Reservation $first 'initial') -cne '2.0.2') {
        throw 'Initial reservation did not use 2.0.2.'
    }
    $head = Invoke-TestGit $remote @('rev-parse','master')
    if ((Invoke-Reservation $first 'rerun') -cne '2.0.2' -or $head -cne (Invoke-TestGit $remote @('rev-parse','master'))) {
        throw 'Rerun did not reuse the existing reservation.'
    }
    $second = New-UserPush 'second-user-change'
    $hook = "#!/bin/sh`nif [ ! -f rejected-once-marker ]; then`n  touch rejected-once-marker`n  exit 1`nfi`nexit 0`n"
    $hookPath = Join-Path $remote 'hooks/pre-receive'
    [IO.File]::WriteAllText($hookPath,$hook,$utf8)
    & $bash -c 'chmod +x "$1"' -- (Convert-TestPath $hookPath)
    if ((Invoke-Reservation $second 'retry') -cne '2.0.3' -or -not [IO.File]::ReadAllText((Join-Path $testRoot 'retry.log')).Contains('Reservation push attempt 1 failed')) {
        throw 'Rejected-push retry was not exercised successfully.'
    }
    $third = New-UserPush 'third-user-change'
    $fourth = New-UserPush 'fourth-user-change'
    if ((Invoke-Reservation $fourth 'newer-event') -cne '2.0.4' -or (Invoke-Reservation $third 'older-event') -cne '2.0.5') {
        throw 'Pending events did not receive distinct sequential versions.'
    }
    foreach ($name in @('second-user-change','third-user-change','fourth-user-change')) {
        if ((Invoke-TestGit $remote @('show',"master:$name.txt")) -cne $name) {
            throw 'A user commit was lost.'
        }
    }
    $fifth = New-UserPush 'fifth-user-change'
    $env:MOCK_CENTRAL_VERSION = '2.0.6'
    $actual = Invoke-Reservation $fifth 'published-version'
    if ($actual -cne '2.0.7') {
        throw ("An already published version was not skipped; got $actual. " + [IO.File]::ReadAllText((Join-Path $testRoot 'published-version.log')))
    }
    $sixth = New-UserPush 'sixth-user-change'
    $head = Invoke-TestGit $remote @('rev-parse','master')
    $env:MOCK_CENTRAL_STATUS = '503'
    Invoke-Reservation $sixth 'central-unavailable' -ExpectFailure
    if ($head -cne (Invoke-TestGit $remote @('rev-parse','master'))) {
        throw 'Unavailable Central changed the version counter.'
    }
    Write-Output 'Passed release reservation integration checks: sequential versions, reruns, retries, pending events, user commits, exact source isolation, published versions and Central failure.'
} finally {
    foreach ($name in $environment.Keys) {
        [Environment]::SetEnvironmentVariable($name,$environment[$name],'Process')
    }
    $resolvedRoot = [IO.Path]::GetFullPath($testRoot)
    $tempRoot = [IO.Path]::GetFullPath([IO.Path]::GetTempPath())
    if (-not $resolvedRoot.StartsWith($tempRoot,[StringComparison]::OrdinalIgnoreCase) -or [IO.Path]::GetFileName($resolvedRoot) -notlike 'gurux-publish-tests-*') {
        throw 'Refusing to delete outside the publication-test temporary root.'
    }
    if (Test-Path -LiteralPath $resolvedRoot) {
        Remove-Item -LiteralPath $resolvedRoot -Recurse -Force
    }
}
