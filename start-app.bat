@echo off
cd /d "%~dp0"
if exist "target\release\quran-100-ahkam.exe" (
  echo Starting Quran 100 Ahkamat Rust Server on http://127.0.0.1:3080 ...
  start "" http://127.0.0.1:3080
  "target\release\quran-100-ahkam.exe"
) else (
  call "C:\Program Files (x86)\Microsoft Visual Studio\18\BuildTools\VC\Auxiliary\Build\vcvarsall.bat" x64 -vcvars_ver=14.44
  cargo run --release
)
