<# : StockFlow - gerador do instalador para Windows. Este bloco e do cmd; depois dele, tudo e PowerShell.
@echo off
rem Copie SO este arquivo para qualquer pasta do Windows e de dois cliques. Nao precisa de nada instalado,
rem nem de administrador. O instalador e o zip portatil aparecem nesta mesma pasta.
set "STOCKFLOW_DESTINO=%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -Command "Invoke-Expression ([IO.File]::ReadAllText('%~f0', [Text.Encoding]::UTF8))"
echo.
pause
exit /b
#>

# Gera, na pasta deste arquivo:
#   StockFlow-Setup-<versao>.exe    instala em Program Files, com atalhos no menu Iniciar e na área de trabalho
#   StockFlow-<versao>-portatil.zip  a mesma coisa sem instalar: extrair e abrir StockFlow.exe
#
# Tudo o que é baixado (código do GitHub, JDK 21, Node, WiX, dependências do Maven e do npm) fica numa
# pasta temporária, apagada no final, inclusive se der erro. Na máquina sobram só os dois arquivos.

$ErrorActionPreference = "Stop"
$ProgressPreference = "SilentlyContinue"   # a barra de progresso deixa o Invoke-WebRequest muito lento
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

# Repositórios públicos, baixados como zip (não precisa de git). Troque a branch para gerar de outra.
$Github = "https://github.com/pezao-sound-projeto-de-extensao"
$Branch = "development"
$Destino = $env:STOCKFLOW_DESTINO

# Versão pela data e hora (1.AA.DDDHH): cada instalador gerado é maior que o anterior, então instalar
# por cima atualiza. O Windows Installer só atualiza para versão maior: dois na mesma hora não atualizam.
$agora = Get-Date
$Versao = "1.{0}.{1}" -f ($agora.Year % 100), ($agora.DayOfYear * 100 + $agora.Hour)

$trabalho = Join-Path ([IO.Path]::GetTempPath()) ("sf-" + [Guid]::NewGuid().ToString("N").Substring(0, 6))
New-Item $trabalho -ItemType Directory | Out-Null

function Executar([string]$descricao, [scriptblock]$comando) {
    Write-Host "==> $descricao" -ForegroundColor Cyan
    & $comando
    if ($LASTEXITCODE -ne 0) { throw "Falhou: $descricao" }
}

# Baixa e extrai um zip em $trabalho (nomes curtos: o PowerShell do Windows tem limite de 260 caracteres por caminho); devolve a pasta onde está $arquivo (ex.: bin\jpackage.exe).
function Baixar([string]$nome, [string]$url, [string]$arquivo) {
    Write-Host "==> Baixando $nome" -ForegroundColor Cyan
    $zip = Join-Path $trabalho "$nome.zip"
    $pasta = Join-Path $trabalho $nome
    Invoke-WebRequest $url -OutFile $zip -UseBasicParsing
    Expand-Archive $zip $pasta
    Remove-Item $zip
    $achado = Get-ChildItem $pasta -Recurse -Filter (Split-Path $arquivo -Leaf) |
        Where-Object { $_.FullName.EndsWith($arquivo) } | Select-Object -First 1
    if (-not $achado) { throw "$arquivo não encontrado no download de $nome" }
    return $achado.FullName.Substring(0, $achado.FullName.Length - $arquivo.Length).TrimEnd('\')
}

try {
    # 1. Código e ferramentas. JDK 21 de propósito: o jpackage dele usa o WiX 3 (o WiX 4+ só entra no JDK 24).
    $backend = Baixar "back" "$Github/Back-end/archive/refs/heads/$Branch.zip" "mvnw.cmd"
    if (-not (Test-Path (Join-Path $backend "src\main\java\sound\pezao\backend\desktop\StockFlowDesktop.java"))) {
        throw "A branch $Branch do Back-end ainda não tem o executável (pasta desktop). Troque `$Branch no topo deste arquivo."
    }
    $front = Baixar "front" "$Github/Front-end/archive/refs/heads/$Branch.zip" "package.json"
    $jdk = Baixar "jdk" "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse" "bin\jpackage.exe"
    # Parênteses em volta: sem eles o Invoke-RestMethod passa a lista inteira como um item só para o Where-Object.
    $versaoNode = ((Invoke-RestMethod "https://nodejs.org/dist/index.json" -UseBasicParsing) |
        Where-Object { $_.version -like "v22.*" -and $_.files -contains "win-x64-zip" } | Select-Object -First 1).version
    $node = Baixar "node" "https://nodejs.org/dist/$versaoNode/node-$versaoNode-win-x64.zip" "node.exe"
    $wix = Baixar "wix" "https://github.com/wixtoolset/wix3/releases/download/wix3141rtm/wix314-binaries.zip" "candle.exe"

    $env:JAVA_HOME = $jdk
    $env:Path = "$jdk\bin;$node;$wix;$env:Path"
    # Caches do Maven e do npm também dentro de $trabalho, para irem embora no final.
    $env:MAVEN_USER_HOME = Join-Path $trabalho "m2"
    $env:npm_config_cache = Join-Path $trabalho "npm-cache"

    # 2. Build do React, servido pelo próprio Spring Boot a partir de src/main/resources/static.
    Push-Location $front
    try {
        $env:VITE_API_BASE_URL = "/api"
        Executar "npm ci (front)" { npm ci --no-audit --no-fund }
        Executar "build do front" { npm run build }
    } finally {
        Pop-Location
    }
    $static = Join-Path $backend "src\main\resources\static"
    if (Test-Path $static) { Remove-Item $static -Recurse -Force }
    Copy-Item (Join-Path $front "dist") $static -Recurse
    # O index.html carrega /env-config.js (no Docker quem gera é o env.sh do nginx).
    Set-Content (Join-Path $static "env-config.js") 'window._env_ = { VITE_API_BASE_URL: "/api" };' -Encoding Ascii

    # 3. Jar único com o profile desktop (SQLite + entrada pela bandeja). Os testes rodam no CI.
    Push-Location $backend
    try {
        Executar "jar do backend" {
            .\mvnw.cmd -B -Pdesktop clean package -DskipTests "-Dmaven.repo.local=$env:MAVEN_USER_HOME\repository"
        }
    } finally {
        Pop-Location
    }

    # 4. Pasta portátil: jar + JVM com StockFlow.exe. Sem --win-console, o Windows não abre o console.
    # O ícone (logo do site) vale para o .exe, os atalhos e o instalador.
    $icone = Join-Path $backend "desktop\stockflow.ico"
    $entrada = Join-Path $trabalho "jpackage-entrada"
    $saida = Join-Path $trabalho "saida"
    New-Item $entrada -ItemType Directory | Out-Null
    Copy-Item (Join-Path $backend "target\app.jar") $entrada
    # Memória para um usuário só (testado com fotos de 48 MP): ~330 MB aberto, ~520 MB no pico.
    # Fica o G1: com o SerialGC a foto de 48 MP não cabe nos 256 MB.
    $memoria = "-Xmx256m -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=64m -Xss512k"
    Executar "jpackage (pasta portátil)" {
        jpackage --type app-image --name StockFlow --app-version $Versao --vendor "Grupo 10-2CCOA-2026" `
            --input $entrada --main-jar app.jar --java-options $memoria --icon $icone --dest $saida `
            --java-options '-Dstockflow.pasta=$ROOTDIR/dados'
    }
    $zipPortatil = Join-Path $Destino "StockFlow-$Versao-portatil.zip"
    Compress-Archive (Join-Path $saida "StockFlow") $zipPortatil -Force

    # 5. Instalador. O upgrade-uuid é fixo: instalar uma versão nova substitui a anterior (os dados ficam).
    # Pergunta a pasta e os atalhos; desktop\instalador\main.wxs libera a pasta dados para todos os usuários,
    # abre o firewall para a rede local e põe "Iniciar o StockFlow" na tela final.
    $instalador = $null
    $env:STOCKFLOW_INSTALADOR = Join-Path $backend "desktop\instalador" # também lida pelo main.wxs (imagens)
    try {
        Executar "jpackage (instalador)" {
            jpackage --type exe --app-image (Join-Path $saida "StockFlow") --name StockFlow --app-version $Versao `
                --vendor "Grupo 10-2CCOA-2026" --description "StockFlow - estoque, orçamentos e encomendas" `
                --win-menu --win-menu-group StockFlow --win-shortcut --win-shortcut-prompt --win-dir-chooser `
                --resource-dir $env:STOCKFLOW_INSTALADOR `
                --win-upgrade-uuid "5f3c2a7e-1b4d-4c8e-9a6f-0d2e7b9c4a11" --icon $icone --dest $saida
        }
        $instalador = Join-Path $Destino "StockFlow-Setup-$Versao.exe"
        Move-Item (Join-Path $saida "StockFlow-$Versao.exe") $instalador -Force
    } catch {
        Write-Warning "O instalador não foi gerado ($_). A versão portátil está pronta."
    }

    Write-Host ""
    Write-Host "Pronto (versão $Versao):" -ForegroundColor Green
    if ($instalador) { Write-Host "  $instalador" }
    Write-Host "  $zipPortatil"
    Write-Host "Os dados (banco, imagens, e-mail e logs) ficam na subpasta dados da pasta onde o StockFlow for instalado ou extraído."
} catch {
    Write-Host ""
    Write-Host "ERRO: $_" -ForegroundColor Red
} finally {
    Write-Host "==> Apagando os arquivos temporários" -ForegroundColor Cyan
    Set-Location ([IO.Path]::GetTempPath())
    Remove-Item $trabalho -Recurse -Force -ErrorAction SilentlyContinue
    if (Test-Path $trabalho) { Write-Warning "Não deu para apagar tudo de $trabalho; pode apagar à mão." }
}
