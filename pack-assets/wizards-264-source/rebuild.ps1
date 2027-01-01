param(
 [Parameter(Mandatory=$true)][string]$Originals,
 [string]$Libraries="$env:APPDATA/PrismLauncher/libraries"
)
$ErrorActionPreference='Stop'
$source=Resolve-Path -LiteralPath $Originals
$root=Resolve-Path -LiteralPath $Libraries
Push-Location $PSScriptRoot
try{
 $lock=Get-Content ./inputs.json -Raw|ConvertFrom-Json
 $paths=foreach($mod in $lock){
  $f=Join-Path $source $mod.name
  if((Get-FileHash -LiteralPath $f).Hash -ne $mod.sha256){throw "Arquivo inesperado $f"}
  $f
 }
 $libs=Get-ChildItem -LiteralPath $root -File -Recurse -Filter '*.jar'
 $jars=foreach($n in 'minecraft-26.4-client.jar','asm-9.10.1.jar','asm-tree-9.10.1.jar','asm-commons-9.10.1.jar','gson-2.15.0.jar'){
  $f=$libs|Where-Object Name -eq $n|Select-Object -First 1
  if(!$f){throw "Falta $n em $root"}
  $f.FullName
 }
 $cp=($jars -join ';')
 $null=New-Item -ItemType Directory -Force build
 javac -proc:none -cp $cp -d build src/*.java
 if($LASTEXITCODE){throw 'Erro de compilação. Verifique JDK 25 e as bibliotecas da 26.4.'}
 java -cp "build;$cp" Port @paths
 if($LASTEXITCODE){throw 'Falha na adaptação'}
 Get-FileHash build/*-nouc264-dev.jar |Format-List Path,Hash
}finally{Pop-Location}
