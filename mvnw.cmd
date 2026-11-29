@IF "%DEBUG%" == "" @ECHO OFF
@SETLOCAL EnableExtensions EnableDelayedExpansion

SET "DIRNAME=%~dp0"
IF "%DIRNAME%" == "" SET "DIRNAME=."

IF EXIST "C:\Users\shrav\.m2\apache-maven-3.9.11\bin\mvn.cmd" (
    "C:\Users\shrav\.m2\apache-maven-3.9.11\bin\mvn.cmd" %*
) ELSE (
    mvn %*
)
