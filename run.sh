#!/bin/sh
# Run from project root so dist/ and lib/ are found.
cd "$(dirname "$0")"
exec java -Djava.awt.headless=true -cp "dist/Arriety.jar:lib/*" com.girlkun.server.ServerManager
