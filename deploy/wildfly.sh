#!/usr/bin/env bash
# Laboratorio: arranca / detiene / muestra el log de WildFly 26.1 (puertos estandar: http 8080, consola 9990 (el perfil local de los frontends espera localhost:8080)).
set -euo pipefail
cd "$(dirname "$0")"
WF=wildfly-26.1.3.Final
set +u; source ~/.sdkman/bin/sdkman-init.sh >/dev/null 2>&1 || true; set -u
mkdir -p logs

case "${1:-}" in
  start)
    nohup "$WF/bin/standalone.sh" > logs/wildfly-consola.log 2>&1 &
    echo "WildFly arrancando (pid $!). Log: $WF/standalone/log/server.log"
    for _ in $(seq 1 60); do
      grep -q "WFLYSRV0025\|WFLYSRV0026" "$WF/standalone/log/server.log" 2>/dev/null && break; sleep 2
    done
    grep -E "WFLYSRV0025|WFLYSRV0026" "$WF/standalone/log/server.log" | tail -1 ;;
  stop)
    "$WF/bin/jboss-cli.sh" --connect --controller=localhost:9990 command=:shutdown ;;
  log)
    tail -n "${2:-80}" -f "$WF/standalone/log/server.log" ;;
  *)
    echo "Uso: $0 start | stop | log [lineas]"; exit 1 ;;
esac
