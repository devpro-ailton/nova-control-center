#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname -- "${BASH_SOURCE[0]}")/.."
python3 -m unittest discover -s tests -v
for script in scripts/*.sh; do bash -n "$script"; done
python3 - <<'PY'
import json,xml.etree.ElementTree as ET
json.load(open('frontend/composer.json'))
root=ET.parse('backend/pom.xml').getroot()
ns={'m':'http://maven.apache.org/POM/4.0.0'}
assert root.tag=='{http://maven.apache.org/POM/4.0.0}project'
assert root.findtext('m:modelVersion',namespaces=ns)=='4.0.0'
assert root.findtext('m:version',namespaces=ns)=='5.0.0'
assert 'maven-4.0.0.xsd' in root.attrib['{http://www.w3.org/2001/XMLSchema-instance}schemaLocation']
print('Modelo Maven 4.0.0 e versão do aplicativo 5.0.0 validados.')
print('Manifestos JSON e XML válidos; scripts Bash sem erros de sintaxe.')
PY
if command -v node >/dev/null; then node --check frontend/public/js/history.js; node tests/test_history_chart.js; echo 'JavaScript: sintaxe validada.'; fi
if command -v mvn >/dev/null; then (cd backend && mvn -B test); else echo 'Maven não disponível: testes Java serão executados no build Docker.'; fi
if command -v php >/dev/null; then
    find frontend -name '*.php' -not -path '*/vendor/*' -not -name '*.blade.php' -print0 | xargs -0 -r -n 1 php -l
else echo 'PHP não disponível: validação de runtime será realizada no servidor.'; fi
