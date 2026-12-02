Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\infra-common.ps1"

$compose = Get-BraseaComposeArguments
$topic = 'brasea.foundation.smoke'
$bootstrap = 'localhost:9092'
$tools = '/opt/kafka/bin'

docker compose @compose exec -T kafka "$tools/kafka-topics.sh" --bootstrap-server $bootstrap --create --if-not-exists --topic $topic --partitions 1 --replication-factor 1
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$payload = 'brasea-foundation-smoke'
$payload | docker compose @compose exec -T kafka "$tools/kafka-console-producer.sh" --bootstrap-server $bootstrap --topic $topic
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$consumed = docker compose @compose exec -T kafka "$tools/kafka-console-consumer.sh" --bootstrap-server $bootstrap --topic $topic --from-beginning --max-messages 1 --timeout-ms 20000
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
if ($consumed -notmatch 'brasea-foundation-smoke') {
  Write-Error "A mensagem sintética não foi consumida."
  exit 1
}

docker compose @compose exec -T kafka "$tools/kafka-topics.sh" --bootstrap-server $bootstrap --delete --topic $topic
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Write-Output "Kafka smoke: publicação, consumo e remoção do tópico de teste concluídos."
