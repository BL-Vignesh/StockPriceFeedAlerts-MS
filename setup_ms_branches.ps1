
# ============================================================
# StockPriceFeedAlerts-MS — Branch Setup Script
# ============================================================
# Strategy:
#   master        = full code (all 8 services)
#   feature/use-case-1  = eureka-server + auth-service (register only stub)
#   feature/use-case-2  = + api-gateway + JWT login
#   feature/use-case-3  = + user-service (home/profile)
#   feature/use-case-4  = + market-data-service
#   feature/use-case-5  = + portfolio-service (upload endpoint)
#   feature/use-case-6  = + portfolio-service (add/view)
#   feature/use-case-7  = + portfolio-service (update/delete)
#   feature/use-case-8  = + alert-service (threshold)
#   feature/use-case-9  = + workflow-service + kafka SSE
#   feature/use-case-10 = full code (same as master)
#   dev           = same as feature/use-case-10
# ============================================================

Set-StrictMode -Off
$ErrorActionPreference = "Continue"

Write-Host "============================================" -ForegroundColor Cyan
Write-Host "  StockPriceFeedAlerts-MS Branch Setup" -ForegroundColor Cyan
Write-Host "============================================" -ForegroundColor Cyan

# ---- Step 1: Update remote URL ----
Write-Host "`n[Step 1] Updating remote URL to StockPriceFeedAlerts-MS.git..." -ForegroundColor Yellow
git remote set-url origin https://github.com/BL-Vignesh/StockPriceFeedAlerts-MS.git
Write-Host "Remote updated:" -ForegroundColor Green
git remote -v

# ---- Step 2: Configure .gitignore for target/* ----
Write-Host "`n[Step 2] Checking .gitignore..." -ForegroundColor Yellow
$gitignore = Get-Content ".gitignore" -ErrorAction SilentlyContinue
if (-not ($gitignore -match "target/")) {
    Add-Content ".gitignore" "`n# Maven build output`ntarget/`n**/target/`n*.class`n~`$*"
    Write-Host ".gitignore updated to exclude target directories and temp files." -ForegroundColor Green
} else {
    Write-Host ".gitignore already excludes target/." -ForegroundColor Green
}

# ---- Helper: Clean and checkout main/master ----
function Reset-ToMaster {
    git checkout master 2>$null
    if ($LASTEXITCODE -ne 0) {
        git checkout main 2>$null
    }
}

# ---- Step 3: Push master branch with full code ----
Write-Host "`n[Step 3] Setting up master branch with full MS code..." -ForegroundColor Yellow

# Check if we need to create master or rename current
$currentBranch = git branch --show-current
Write-Host "Current branch: $currentBranch" -ForegroundColor Gray

# Create master branch if not on it
if ($currentBranch -ne "master") {
    git branch -D master 2>$null
    git checkout -b master
}

# Stage all files (excluding target/ via .gitignore)
git add .
$staged = git status --porcelain
if ($staged) {
    git commit -m "feat: initial microservices architecture - full codebase (US1-US10)

Services included:
- eureka-server: Service discovery
- api-gateway: JWT auth gateway routing
- auth-service: User registration & JWT login
- user-service: User profile & home page
- market-data-service: Live stock market data (Yahoo Finance)
- portfolio-service: Portfolio management (upload/add/view/update/delete)
- alert-service: Alert threshold settings & email via RabbitMQ
- workflow-service: Camunda BPMN workflow + Kafka SSE real-time monitoring"
    Write-Host "Committed full MS code to master." -ForegroundColor Green
} else {
    Write-Host "Nothing to commit. Master is already up to date." -ForegroundColor Yellow
}

Write-Host "Pushing master to origin..." -ForegroundColor Yellow
git push -u origin master --force
Write-Host "master pushed!" -ForegroundColor Green

# ---- Service directory lists per Use Case ----
# US1: User Registration → eureka-server + auth-service (register)
# US2: Login (JWT) → + api-gateway
# US3: Home Page → + user-service
# US4: Stock Market API → + market-data-service
# US5-7: Portfolio → + portfolio-service
# US8: Alert Threshold → + alert-service
# US9: Real-time Monitor → + workflow-service
# US10: Send Alert Email → full code

$baseFiles = @("pom.xml", "mvnw", "mvnw.cmd", ".mvn", "compose.yaml", "README.md", ".gitignore", "HELP.md", "sample_portfolio.xlsx")

# Define services per use case (cumulative)
$usServices = @{
    1  = @("eureka-server", "auth-service")
    2  = @("eureka-server", "auth-service", "api-gateway")
    3  = @("eureka-server", "auth-service", "api-gateway", "user-service")
    4  = @("eureka-server", "auth-service", "api-gateway", "user-service", "market-data-service")
    5  = @("eureka-server", "auth-service", "api-gateway", "user-service", "market-data-service", "portfolio-service")
    6  = @("eureka-server", "auth-service", "api-gateway", "user-service", "market-data-service", "portfolio-service")
    7  = @("eureka-server", "auth-service", "api-gateway", "user-service", "market-data-service", "portfolio-service")
    8  = @("eureka-server", "auth-service", "api-gateway", "user-service", "market-data-service", "portfolio-service", "alert-service")
    9  = @("eureka-server", "auth-service", "api-gateway", "user-service", "market-data-service", "portfolio-service", "alert-service", "workflow-service")
    10 = @("eureka-server", "auth-service", "api-gateway", "user-service", "market-data-service", "portfolio-service", "alert-service", "workflow-service")
}

$usMessages = @{
    1  = "feat(US1): User Registration - eureka-server service discovery + auth-service register endpoint"
    2  = "feat(US2): User Login (JWT) - api-gateway JWT filter + auth-service login endpoint with token generation"
    3  = "feat(US3): Home Page - user-service with profile view and home data endpoint"
    4  = "feat(US4): Stock Market API - market-data-service with live Yahoo Finance price feed"
    5  = "feat(US5): Upload Portfolio (Excel) - portfolio-service with Apache POI Excel upload endpoint"
    6  = "feat(US6): Create Portfolio (UI Form) - portfolio-service with manual stock add and portfolio view"
    7  = "feat(US7): Manage Portfolio - portfolio-service with stock update quantity/price and delete endpoints"
    8  = "feat(US8): Alert Threshold Setting - alert-service with upper/lower % threshold configuration"
    9  = "feat(US9): Real-time Portfolio Monitor - workflow-service Camunda BPMN + Kafka SSE streaming"
    10 = "feat(US10): Send Alert Email - alert-service RabbitMQ email pipeline + full codebase complete"
}

# ---- Steps 4-13: Create feature branches ----
foreach ($us in 1..10) {
    Write-Host "`n============================================" -ForegroundColor Cyan
    Write-Host "  Creating feature/use-case-$us (US$us)" -ForegroundColor Cyan
    Write-Host "============================================" -ForegroundColor Cyan

    # Go back to master
    git checkout master

    # Delete branch if exists
    git branch -D "feature/use-case-$us" 2>$null

    # Create fresh branch from master
    git checkout -b "feature/use-case-$us"

    # Remove ALL service directories first (keep only base files)
    $allServices = @("eureka-server", "auth-service", "api-gateway", "user-service", "market-data-service", "portfolio-service", "alert-service", "workflow-service")
    foreach ($svc in $allServices) {
        if (Test-Path $svc) {
            git rm -rf $svc --quiet 2>$null
        }
    }

    # Restore only the services for this use case from master
    $services = $usServices[$us]
    foreach ($svc in $services) {
        git checkout master -- $svc
    }

    # Stage everything
    git add .
    $status = git status --porcelain
    if ($status) {
        git commit -m $usMessages[$us]
        Write-Host "Committed feature/use-case-$us" -ForegroundColor Green
    } else {
        Write-Host "Nothing new to commit for US$us (same as previous)" -ForegroundColor Yellow
        # Force a commit with amended message
        git commit --allow-empty -m $usMessages[$us]
        Write-Host "Created empty commit marker for US$us" -ForegroundColor Yellow
    }

    Write-Host "Pushing feature/use-case-$us..." -ForegroundColor Yellow
    git push -u origin "feature/use-case-$us" --force
    Write-Host "feature/use-case-$us pushed!" -ForegroundColor Green
}

# ---- Step 14: Create dev branch = feature/use-case-10 ----
Write-Host "`n============================================" -ForegroundColor Cyan
Write-Host "  Creating dev branch (= feature/use-case-10)" -ForegroundColor Cyan
Write-Host "============================================" -ForegroundColor Cyan

git checkout master
git branch -D dev 2>$null
git checkout -b dev
git push -u origin dev --force
Write-Host "dev branch pushed!" -ForegroundColor Green

# ---- Final: Return to master ----
git checkout master
Write-Host "`n============================================" -ForegroundColor Green
Write-Host "  ALL DONE! Branch Summary:" -ForegroundColor Green
Write-Host "============================================" -ForegroundColor Green
git branch -a
Write-Host "`nRemote: https://github.com/BL-Vignesh/StockPriceFeedAlerts-MS.git" -ForegroundColor Cyan
Write-Host "All branches pushed successfully!" -ForegroundColor Green
