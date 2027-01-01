$ErrorActionPreference='Stop'
function Compare-WizContent([IO.Compression.ZipArchive]$before,[IO.Compression.ZipArchive]$after,[string]$id){
 $n=0
 $paths=@($before.Entries|Where-Object {$_.Name -and $_.FullName -match '^(assets|data)/'})
 $outpaths=@($after.Entries|Where-Object {$_.Name -and $_.FullName -match '^(assets|data)/'})
 if($paths.Count -ne $outpaths.Count){throw "count $id"}
 foreach($e in $paths){
  $a=$e.Open();$b=$after.GetEntry($e.FullName).Open()
  try{
   $sha=(Get-FileHash -InputStream $a).Hash
   if($sha -ne (Get-FileHash -InputStream $b).Hash){throw $e.FullName}
   $n++
   "$sha  $id/$($e.FullName)"|Add-Content build/verified.sha256
  }finally{$a.Dispose();$b.Dispose()}
 }
 "$id files=$n all matched"
}
''|Set-Content build/verified.sha256 -NoNewline
foreach($file in Get-ChildItem deps/spell_engine*.jar,deps/wizards*.jar,deps/armor_model*.jar,deps/runes*.jar){
 $orig=[IO.Compression.ZipFile]::OpenRead($file.FullName)
 $out=[IO.Compression.ZipFile]::OpenRead((Resolve-Path ("build/"+$file.BaseName+"-nouc264-dev.jar")))
 try{
  Compare-WizContent $orig $out $file.BaseName
  foreach($e in $orig.Entries|Where-Object {$_.FullName -like 'META-INF/jars/bundle-api*.jar'}){
   $a=[IO.Compression.ZipArchive]::new($e.Open())
   $b=[IO.Compression.ZipArchive]::new($out.GetEntry($e.FullName).Open())
   try{Compare-WizContent $a $b "bundle-api"}finally{$a.Dispose();$b.Dispose()}
  }
 }finally{$orig.Dispose();$out.Dispose()}
}
