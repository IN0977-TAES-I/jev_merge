#!/usr/bin/env python3
"""Recalcula os números da apresentação a partir das respostas brutas do Jev.

Não chama a API e usa só a biblioteca padrão (Python 3.9+).

  python3 scripts/conferir_resultados.py --tabelas
      exibe as tabelas da apresentação final

  python3 scripts/conferir_resultados.py
      confere todas as linhas das tabelas da apresentação

  python3 scripts/conferir_resultados.py --avaliar POSITIVOS NEGATIVOS
      calcula as métricas de uma execução nova (arquivo ou pasta de cada classe)

Regra de acerto (a mesma da planilha): a classe escolhida pelo modelo é a correta
E a probabilidade dela é >= 0,7. Qualquer outro caso, inclusive erro da API, conta
como erro (FN nos cenários com interferência, FP nos sem interferência).
"""
import argparse
import glob
import json
import os
import re
import statistics
import sys

RAIZ = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(RAIZ, "experimento", "results")
LIMIAR = 0.7
POSITIVO = ("interference", "interfere")
NEGATIVO = ("not_interference", "not_interfere")


def ler(caminho):
    """Lê um resultado em um dos três formatos usados no estudo.

    1) JSON do run.ts        {"records": [{"response": {"answers": ...}}]}
    2) JSON do run_3sat.ts   {"records": [{"conflict": ...}]}
    3) saída de console dos scripts em code/ (blocos iniciados por "Scenario:")
    Devolve uma lista de (cenário, escolha, probabilidades, latência_ms).
    """
    texto = open(caminho, encoding="utf-8", errors="replace").read()
    itens = []
    if texto.lstrip().startswith("{"):
        for r in json.loads(texto).get("records", []):
            c = r.get("conflict") or ((r.get("response") or {}).get("answers") or {}).get("conflict")
            itens.append((r["scenario"], c["choice"] if c else None,
                          c["probabilities"] if c else {}, r.get("elapsedMs")))
        return itens
    for bloco in re.split(r"(?m)^Scenario: ", texto)[1:]:
        nome = bloco.split("\n", 1)[0].strip()
        ms = re.search(r"Elapsed: (\d+) ms", bloco)
        m = re.search(r"conflict:\s*\{(.*?probabilities:\s*\{(.*?)\})", bloco, re.S)
        if not m:
            itens.append((nome, None, {}, None))
            continue
        escolha = re.search(r"choice:\s*'([^']+)'", m[1])[1]
        probs = {k: float(v) for k, v in re.findall(r"(\w+):\s*([\d.e-]+)", m[2])}
        itens.append((nome, escolha, probs, int(ms[1]) if ms else None))
    return itens


def carregar(padrao):
    arquivos = sorted(glob.glob(os.path.join(padrao, "*.json")) if os.path.isdir(padrao) else glob.glob(padrao))
    if not arquivos:
        raise FileNotFoundError(padrao)
    return [item for a in arquivos for item in ler(a)]


def acertos(itens, classes):
    return sum(1 for _, escolha, p, _ in itens if escolha in classes and p.get(escolha, 0) >= LIMIAR)


def metricas(positivos, negativos):
    tp = acertos(positivos, POSITIVO)
    tn = acertos(negativos, NEGATIVO)
    fn, fp = len(positivos) - tp, len(negativos) - tn
    precisao = tp / (tp + fp) if tp + fp else 0.0
    recall = tp / (tp + fn) if tp + fn else 0.0
    f1 = 2 * tp / (2 * tp + fp + fn) if tp else 0.0
    acuracia = (tp + tn) / (tp + tn + fp + fn)
    return (tp, fn, tn, fp), (acuracia, precisao, recall, f1)


def formatar(contagem, valores):
    return "TP={:<3} FN={:<3} TN={:<3} FP={:<3}".format(*contagem) + \
           " acc={:.4f} prec={:.4f} recall={:.4f} F1={:.4f}".format(*valores)


TOY = "java/interference_qwen_java_toy_dataset", "java/no-interference_qwen_java_toy_dataset"
MERGE = "java/interference_reduced_mergedataset", "java/no-interference_reduced_mergedataset"
EXP006 = "mergedataset/basic/EXP006-R001/12-29_20-11-2026_EXP006-R001_"

# (rótulo, (TP, FN, TN, FP) mostrado na apresentação, (positivos, negativos) ou None)
APRESENTACAO = [
    ("Java Toy | Basic (EXP-003)", (10, 0, 10, 0),
     (f"round3/{TOY[0]}", f"round3/{TOY[1]}")),
    ("Java Toy | Pro (EXP-013)", (10, 0, 9, 1),
     (f"pro/exp013_round3/{TOY[0]}", f"pro/exp013_round3/{TOY[1]}")),
    ("Java Toy | 3SAT (EXP-032)", (10, 0, 9, 1), None),
    ("MergeDataset | Basic (EXP-006)", (10, 6, 17, 85),
     (EXP006 + "interference_BASIC_mergedataset.json", EXP006 + "no_interference_BASIC_mergedataset.json")),
    ("MergeDataset | Pro (EXP-020)", (7, 10, 33, 61),
     (f"pro/exp019_round3_clean/{MERGE[0]}", f"pro/exp019_round3_clean/{MERGE[1]}")),
    ("MergeDataset | 3SAT (EXP-037)", (11, 6, 42, 51), None),
]


def decimal(valor, casas=4):
    return f"{valor:.{casas}f}".replace(".", ",")


def mostrar_tabelas():
    """Exibe as tabelas da apresentação final, indicando a origem de cada linha."""
    linhas = {}
    divergencias = 0
    for rotulo, esperado, arquivos in APRESENTACAO:
        dataset, prompt = (parte.strip() for parte in rotulo.split("(")[0].split("|"))
        if arquivos is None:
            tp, fn, tn, fp = esperado
            contagem = esperado
            valores = ((tp + tn) / sum(esperado), tp / (tp + fp), tp / (tp + fn), 2 * tp / (2 * tp + fp + fn))
            origem = "informado*"
        else:
            pos, neg = (carregar(os.path.join(RES, a)) for a in arquivos)
            contagem, valores = metricas(pos, neg)
            origem = "recalculado" if contagem == esperado else "DIVERGE"
            divergencias += contagem != esperado
        linhas.setdefault(dataset, []).append((prompt, contagem, valores, origem))

    modelo = "{:<7}{:>4}{:>4}{:>4}{:>4}{:>10}{:>10}{:>8}{:>10}  {}"
    for dataset, itens in linhas.items():
        print(f"\n{dataset}")
        print(modelo.format("Prompt", "TP", "FN", "TN", "FP", "Acurácia", "Precisão", "Recall", "F1-score", "Origem"))
        for prompt, contagem, valores, origem in itens:
            print(modelo.format(prompt, *contagem, *map(decimal, valores), origem))

    jev = next(v for p, _, v, _ in linhas["MergeDataset"] if p == "3SAT")
    comparacao = "{:<15}{:>18}{:>17}"
    print("\nComparação com a análise estática")
    print(comparacao.format("Medida", "Análise estática", "Jev 3SAT*"))
    for nome, estatica, valor in (("Precisão", "0,43", jev[1]), ("Recall", "0,60", jev[2]),
                                  ("F1", "0,50", jev[3]), ("Acurácia", "0,60", jev[0])):
        print(comparacao.format(nome, estatica, decimal(valor)))
    print(comparacao.format("Tempo mediano", "17,8 s", "0,2 a 0,4 s**"))

    print("\nrecalculado: obtido agora das respostas brutas do modelo.")
    print("*  informado na apresentação; as respostas brutas do 3SAT não estão no repositório.")
    print("** latência de outras execuções; o tempo do 3SAT não foi medido.")
    print("Análise estática: preprint arXiv:2310.04269, sobre outro conjunto de dados.")
    return 1 if divergencias else 0


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--avaliar", nargs=2, metavar=("POSITIVOS", "NEGATIVOS"))
    ap.add_argument("--tabelas", action="store_true", help="exibe as tabelas da apresentação final")
    args = ap.parse_args()

    if args.tabelas:
        return mostrar_tabelas()

    if args.avaliar:
        pos, neg = carregar(args.avaliar[0]), carregar(args.avaliar[1])
        print(f"cenários: {len(pos)} com interferência, {len(neg)} sem")
        print(formatar(*metricas(pos, neg)))
        tempos = [t for *_, t in pos + neg if t is not None]
        if tempos:
            print(f"latência mediana: {statistics.median(tempos):.0f} ms")
        return 0

    divergencias = 0
    for rotulo, esperado, arquivos in APRESENTACAO:
        if arquivos is None:
            print(f"[SEM DADOS] {rotulo}: respostas brutas não registradas; apresentação mostra "
                  "TP={} FN={} TN={} FP={}".format(*esperado))
            continue
        pos, neg = (carregar(os.path.join(RES, a)) for a in arquivos)
        contagem, valores = metricas(pos, neg)
        ok = contagem == esperado
        divergencias += not ok
        print(f"[{'OK' if ok else 'DIVERGE'}] {rotulo} ({len(pos)}+{len(neg)} cenários)")
        print("      " + formatar(contagem, valores))
        tempos = [t for *_, t in pos + neg if t is not None]
        if tempos:
            print(f"      latência mediana: {statistics.median(tempos):.0f} ms")
    print(f"\nDivergências: {divergencias}")
    return 1 if divergencias else 0


if __name__ == "__main__":
    sys.exit(main())
