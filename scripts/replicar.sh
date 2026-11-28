#!/usr/bin/env bash
# Ponto de entrada da replicação (usado pelo contêiner).
set -euo pipefail

raiz="$(cd "$(dirname "$0")/.." && pwd)"
exp="$raiz/experimento"
dados="$raiz/datasets"
tsx="$exp/node_modules/.bin/tsx"
conferir="$raiz/scripts/conferir_resultados.py"

ajuda() {
  cat <<'FIM'
Uso: replicar <comando> [opções]

Sem chamar a API:
  resultados                exibe as tabelas da apresentação final (padrão)
  conferir                  recalcula os números da apresentação a partir das respostas brutas
  listar                    lista os cenários que cada execução usaria

Chamam a API (exigem TYPESAFE_API_KEY). Aceitam --limit N para um teste barato.
  toy-basic                 Java Toy, Basic                      20 chamadas
  toy-pro                   Java Toy, Pro                        20 chamadas
  toy-pro-sem-comentarios   Java Toy, Pro, sem comentários       20 chamadas
  merge-basic               MergeDataset, Basic (sem --limit)   118 chamadas
  merge-pro                 MergeDataset, Pro                   111 chamadas
  3sat-toy                  Java Toy, 3SAT (não verificado)      20 chamadas
  3sat-merge                MergeDataset, 3SAT (não verificado) 111 chamadas
FIM
}

exigir_chave() {
  if [ -z "${TYPESAFE_API_KEY:-}" ]; then
    echo "Defina TYPESAFE_API_KEY (arquivo .env na raiz do projeto ou variável de ambiente)." >&2
    exit 1
  fi
}

nova_saida() {
  saida="$exp/results/replica/$1-$(date +%Y%m%d-%H%M%S)"
  mkdir -p "$saida"
}

# executar_run <nome> <pasta do dataset> <modelo do nome da pasta> [opções do run.ts]
executar_run() {
  local nome="$1" base="$2" modelo="$3"
  shift 3
  exigir_chave
  nova_saida "$nome"
  "$tsx" "$exp/run.ts" --language java --datasets-dir "$base" --name-template "$modelo" --results-dir "$saida" "$@"
  echo
  python3 "$conferir" --avaliar "$saida/java/${modelo/\{kind\}/interference}" "$saida/java/${modelo/\{kind\}/no-interference}"
}

executar_3sat() {
  local nome="$1" base="$2" modelo="$3"
  shift 3
  exigir_chave
  nova_saida "$nome"
  echo "Atenção: a configuração original do 3SAT não foi registrada; os números podem não coincidir."
  "$tsx" "$exp/run_3sat.ts" --variant v1_faithful --datasets-dir "$base" --name-template "$modelo" --results-dir "$saida" "$@"
  echo
  python3 "$conferir" --avaliar \
    "$saida/v1_faithful/*_${modelo/\{kind\}/interference}.json" \
    "$saida/v1_faithful/*_${modelo/\{kind\}/no-interference}.json"
}

comando="${1:-resultados}"
[ $# -gt 0 ] && shift
cd "$exp"

TOY='{kind}_qwen_java_toy_dataset'
MERGE='{kind}_reduced_mergedataset'

case "$comando" in
  resultados) python3 "$conferir" --tabelas ;;
  conferir) python3 "$conferir" ;;
  listar)
    # --list não chama a API, mas o run.ts exige que a variável exista
    for par in "toy|$TOY" "merge-118|$MERGE" "merge-111|$MERGE"; do
      echo "### datasets/${par%%|*}"
      TYPESAFE_API_KEY="somente-listagem" "$tsx" "$exp/run.ts" --language java \
        --datasets-dir "$dados/${par%%|*}" --name-template "${par#*|}" --list | grep '^==='
    done ;;
  toy-basic) executar_run toy-basic "$dados/toy" "$TOY" "$@" ;;
  toy-pro) executar_run toy-pro "$dados/toy" "$TOY" --prompt pro "$@" ;;
  toy-pro-sem-comentarios) executar_run toy-pro-sem-comentarios "$dados/toy" "$TOY" --prompt pro --clean "$@" ;;
  merge-pro) executar_run merge-pro "$dados/merge-111" "$MERGE" --prompt pro --clean "$@" ;;
  merge-basic)
    if [ $# -gt 0 ]; then echo "merge-basic não aceita opções: roda sempre os 118 cenários." >&2; exit 1; fi
    exigir_chave
    exec "$raiz/scripts/rodar_basic_merge.sh" ;;
  3sat-toy) executar_3sat 3sat-toy "$dados/toy" "$TOY" "$@" ;;
  3sat-merge) executar_3sat 3sat-merge "$dados/merge-atual" "$MERGE" "$@" ;;
  ajuda|-h|--help) ajuda ;;
  *) echo "Comando desconhecido: $comando" >&2; ajuda >&2; exit 1 ;;
esac
