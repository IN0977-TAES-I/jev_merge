#!/usr/bin/env bash
# Repete a linha "MergeDataset | Basic" (EXP-006) com os scripts originais em
# experimento/code/mergedataset/basic/, sobre a versão do dataset com 118 pastas.
# Chama a API da TypeSafe 118 vezes.
set -euo pipefail
raiz="$(cd "$(dirname "$0")/.." && pwd)"
exp="$raiz/experimento"
# A chave pode vir do ambiente (contêiner) ou de experimento/.env
[ -n "${TYPESAFE_API_KEY:-}" ] || [ -f "$exp/.env" ] || {
  echo "Defina TYPESAFE_API_KEY ou crie experimento/.env a partir de .env.example"; exit 1; }
[ -d "$exp/node_modules" ] || (cd "$exp" && npm ci)

# Os scripts procuram o dataset na própria pasta, então copiamos os dois para lá.
tmp="$exp/results/replica/.tmp-basic"
rm -rf "$tmp"
mkdir -p "$tmp"
cp -R "$raiz/datasets/merge-118/." "$tmp/"
cp "$exp/code/mergedataset/basic/interference_reduced_mergedataset.ts" \
   "$exp/code/mergedataset/basic/no-interference_reduced_mergedataset.ts" "$tmp/"

saida="$exp/results/replica/basic-merge-$(date +%Y%m%d-%H%M%S)"
mkdir -p "$saida"
cd "$exp"
opcoes=()
if [ -f .env ]; then opcoes=(--env-file=.env); fi
rodar() { node_modules/.bin/tsx ${opcoes[@]+"${opcoes[@]}"} "$tmp/$1"; }
rodar interference_reduced_mergedataset.ts | tee "$saida/interference.json"
rodar no-interference_reduced_mergedataset.ts | tee "$saida/no_interference.json"
rm -rf "$tmp"

echo
python3 "$raiz/scripts/conferir_resultados.py" --avaliar "$saida/interference.json" "$saida/no_interference.json"
