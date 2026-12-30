param([ValidateSet('start','stop','status','build')][string]$Action='start', [switch]$Verify)
$ErrorActionPreference='Stop'
$savedEnv = @{}
foreach ($k in 'TEMP','TMP','SPRING_CONFIG_ADDITIONAL_LOCATION','VITE_API_BASE_URL') { $savedEnv[$k]=[Environment]::GetEnvironmentVariable($k) }
Push-Location $PSScriptRoot
try {
$run=(Resolve-Path (Join-Path $PSScriptRoot '../.runtime')).Path
$web=Join-Path $PSScriptRoot 'front'
$jar=Join-Path $PSScriptRoot 'backend/target/trading-0.0.1-SNAPSHOT.jar'
$env:TEMP=$env:TMP=(New-Item -ItemType Directory -Force "$run/temp").FullName
$ports=[ordered]@{mysql=13307;api=8081;web=5174}
$profile = 'yx_showcase'
if($Verify){ $profile='yx_qa'; $ports.api=8082; $ports.web=5175 }
function InstanceName($name) {
    if($Verify -and $name -ne 'mysql'){return "verify-$name"}
    return $name
}
function Listening($port) {
    return [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners().Port -contains $port
}
function Owned($name) {
    $record="$run/$(InstanceName $name).pid"
    if(!(Test-Path $record)){return $null}
    $num=[int]([IO.File]::ReadAllText($record).Trim())
    $p=Get-Process -Id $num -ErrorAction SilentlyContinue
    if(!$p){return $null}
    $marker=@{mysql="$run\mysql.ini";api=$jar;web="$web\node_modules\vite\bin\vite.js"}[$name].Replace('/','\')
    $cmd=(Get-CimInstance Win32_Process -Filter "ProcessId=$num").CommandLine
    if($cmd -and $cmd.Replace('/','\').Contains($marker)){return $p}
    return $null
}
function Launch($name,$exe,$arguments,$dir) {
    $proc=Owned $name
    if(!$proc){
        if(Listening $ports[$name]){throw "Port $($ports[$name]) is already used by another process"}
        $proc=Start-Process -FilePath $exe -ArgumentList $arguments -WorkingDirectory $dir -WindowStyle Hidden -PassThru -RedirectStandardOutput "$run/$(InstanceName $name).out.log" -RedirectStandardError "$run/$(InstanceName $name).err.log"
        $proc.Id | Set-Content "$run/$(InstanceName $name).pid" -Encoding ascii
    }
    for($i=0;$i -lt 150;$i++){
        if($proc.HasExited){throw "$name failed. See ../.runtime/$(InstanceName $name).out.log and ../.runtime/$(InstanceName $name).err.log"}
        if(Listening $ports[$name]){Write-Host "$name ready on 127.0.0.1:$($ports[$name])"; return}
        Start-Sleep -Milliseconds 300
    }
    throw "$name startup timed out; check ../.runtime logs"
}
if($Action -eq 'status'){
    foreach($name in $ports.Keys){$p=Owned $name; [pscustomobject]@{Service=$name;Port=$ports[$name];ProjectPID=$p.Id;Listening=(Listening $ports[$name])}}
    return
}
if($Action -eq 'stop'){
    foreach($name in 'web','api','mysql'){
        if ($name -eq 'mysql' -and ($Verify -or (Listening 8082))) { continue }
        $proc=Owned $name
        if(!$proc){continue}
        if($name -eq 'mysql'){
            & mysqladmin.exe "--defaults-file=$run\admin.cnf" shutdown
            if($LASTEXITCODE){throw 'MySQL stop failed'}
        }else{Stop-Process -InputObject $proc}
        if(!$proc.WaitForExit(15000)){throw "$name still running"}
        Write-Host "$name stopped"
    }
    return
}
if(!(Test-Path "$run/$profile.properties")){throw 'Local database profile is missing'}
Launch mysql (Get-Command mysqld.exe).Source "--defaults-file=`"$run\mysql.ini`" --console" $run
$env:SPRING_CONFIG_ADDITIONAL_LOCATION=([uri](Resolve-Path "$run/$profile.properties").Path).AbsoluteUri
if(!$env:SPRING_CONFIG_ADDITIONAL_LOCATION){throw 'Missing Spring profile'}
if($Action -eq 'build' -or !(Test-Path $jar)){
    if((Listening 8081) -or (Listening 8082)){throw 'Stop both applications before rebuilding'}
    & "$run/apache-maven-3.9.12/bin/mvn.cmd" -B -ntp -f backend/pom.xml clean package
    if($LASTEXITCODE){throw 'Maven build failed'}
    & npm.cmd --prefix $web run build
    if($LASTEXITCODE){throw 'Vue build failed'}
    if($Action -eq 'build'){return}
}
$java=Join-Path $env:JAVA_HOME 'bin/java.exe'
# Local demonstration only; the application default is disabled.
$demo = if ($env:TRADE_DEMO -eq 'false') {'false'} else {'true'}
Launch api $java "-Dfile.encoding=UTF-8 -jar `"$jar`" --trade.demo=$demo" (Join-Path $PSScriptRoot 'backend')
$env:VITE_API_BASE_URL="http://127.0.0.1:$($ports.api)"
Launch web (Get-Command node.exe).Source "`"$web\node_modules\vite\bin\vite.js`" --host 127.0.0.1 --port $($ports.web) --strictPort" $web
$resp=Invoke-RestMethod "http://127.0.0.1:$($ports.api)/api/category/list" -TimeoutSec 15
if($resp.code -ne 200){throw 'API health check failed'}
Write-Host "Open http://127.0.0.1:$($ports.web)/"
} finally {
    Pop-Location
    foreach ($key in $savedEnv.Keys) { [Environment]::SetEnvironmentVariable($key,$savedEnv[$key]) }
}
