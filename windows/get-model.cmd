@echo off
rem Runs get-model.ps1: Windows blocks .ps1 files by default, and -ExecutionPolicy Bypass applies to this
rem one run only. See get-model.ps1 for the models:  get-model.cmd [hymt3-7b|hymt3-1.8b|translategemma-4b]
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0get-model.ps1" %*
exit /b %ERRORLEVEL%
