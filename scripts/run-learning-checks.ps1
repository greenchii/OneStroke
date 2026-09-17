$ErrorActionPreference = 'Stop'

$repositoryRoot = Resolve-Path (Join-Path $PSScriptRoot '..')

Push-Location (Join-Path $repositoryRoot 'backend')
try {
    & mvn '-Dtest=PracticeEvaluationAsyncContractTests,PracticeEvaluationProcessorIntegrationTests,ChatIntegrationTests' test
    if ($LASTEXITCODE -ne 0) {
        throw "Backend learning checks failed with exit code $LASTEXITCODE"
    }
}
finally {
    Pop-Location
}

Push-Location (Join-Path $repositoryRoot 'frontend')
try {
    & npm test -- --run `
        src/views/practice/practiceEvaluation.test.js `
        src/views/practice/practiceCanvasExport.test.js `
        src/api/modules.test.js
    if ($LASTEXITCODE -ne 0) {
        throw "Frontend learning checks failed with exit code $LASTEXITCODE"
    }
}
finally {
    Pop-Location
}

Write-Output 'OneStroke learning checks passed.'

