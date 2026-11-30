# JEV como Classificador de Interferência para Detecção de Conflitos Semânticos

Projeto da disciplina IN0977, Centro de Informática (CIn/UFPE).

- **Autores:** Richardson Bruno da Silva Andrade e Igor de Lima
- **Orientador:** Prof. Dr. Paulo Borba

O estudo avalia o **Jev** (modelo de decisão da TypeSafe, acessado por API) como classificador de
interferência em cenários de merge Java. Para cada cenário o modelo recebe as versões `base`,
`left`, `right` e `merge` e responde `interference` ou `not_interference`, com probabilidades.

## Conteúdo

| Pasta | O que contém |
|---|---|
| [`apresentacao/`](apresentacao/) | Slides finais: fonte LaTeX (Beamer) e [PDF](apresentacao/apresentacao.pdf) |
| [`experimento/`](experimento/) | Código do experimento (TypeScript, Python, Java), prompts e respostas brutas do modelo em `results/` |
| [`datasets/`](datasets/) | Cópias dos datasets, nas versões usadas em cada execução ([origem](datasets/README.md)) |
| [`resultados/`](resultados/) | Planilha com todas as execuções ([planilha_resultados.xlsx](resultados/planilha_resultados.xlsx)) |
| [`scripts/`](scripts/) | Conferência dos resultados e repetição da linha Basic do MergeDataset |
| [`docs/`](docs/) | Ideias iniciais do projeto |
| [`Dockerfile`](Dockerfile), [`docker-compose.yml`](docker-compose.yml) | [Replicação em contêiner](#replicação-com-docker-recomendada) |
| `saida/` | Respostas das execuções feitas no contêiner (não versionadas) |

## Resultados apresentados

Tabelas da apresentação final. Positivo = cenário com interferência. Para exibi-las no terminal:

```bash
docker compose run --rm replica
```

### Java Toy Dataset

| Prompt | TP | FN | TN | FP | Acurácia | Precisão | Recall | F1-score | Origem |
|---|---|---|---|---|---|---|---|---|---|
| Basic | 10 | 0 | 10 | 0 | 1,0000 | 1,0000 | 1,0000 | 1,0000 | recalculado (EXP-003) |
| Pro | 10 | 0 | 9 | 1 | 0,9500 | 0,9091 | 1,0000 | 0,9524 | recalculado (EXP-013) |
| 3SAT | 10 | 0 | 9 | 1 | 0,9500 | 0,9091 | 1,0000 | 0,9524 | informado\* (EXP-032) |

### MergeDataset

| Prompt | TP | FN | TN | FP | Acurácia | Precisão | Recall | F1-score | Origem |
|---|---|---|---|---|---|---|---|---|---|
| Basic | 10 | 6 | 17 | 85 | 0,2288 | 0,1053 | 0,6250 | 0,1802 | recalculado (EXP-006) |
| Pro | 7 | 10 | 33 | 61 | 0,3604 | 0,1029 | 0,4111 | 0,1647 | recalculado (EXP-020) |
| 3SAT | 11 | 6 | 42 | 51 | 0,4818 | 0,1774 | 0,6471 | 0,2785 | informado\* (EXP-037) |

### Comparação com a análise estática

| Medida | Análise estática | Jev 3SAT\* |
|---|---|---|
| Precisão | 0,43 | 0,1774 |
| Recall | 0,60 | 0,6471 |
| F1 | 0,50 | 0,2785 |
| Acurácia | 0,60 | 0,4818 |
| Tempo mediano | 17,8 s | 0,2 a 0,4 s\*\* |

- **recalculado:** obtido das respostas brutas do modelo que estão no repositório.
- \* **informado:** valor da apresentação; as respostas brutas do 3SAT não estão no repositório.
- \*\* Latência de outras execuções; o tempo do 3SAT não foi medido.
- A análise estática vem do preprint [arXiv:2310.04269](https://arxiv.org/abs/2310.04269), sobre outro
  conjunto de dados.

Antes de comparar linhas, leia as [limitações da replicação](#limitações-da-replicação).

## Replicação com Docker (recomendada)

O contêiner já traz Node.js 22, Python 3, Java 17 e as dependências travadas em
`package-lock.json`. É preciso apenas ter o [Docker](https://docs.docker.com/get-docker/) com o
Compose v2.

### 1. Clonar e construir a imagem

```bash
git clone https://github.com/IN0977-TAES-I/project_ideia.git
cd project_ideia
docker compose build
```

### 2. Exibir e conferir os resultados (sem chave e sem API)

```bash
docker compose run --rm replica resultados
```

```bash
docker compose run --rm replica conferir
```

A saída esperada tem quatro linhas `[OK]`, duas linhas `[SEM DADOS]` (3SAT) e `Divergências: 0`.

```bash
docker compose run --rm replica listar
```

### 3. Informar a chave da API

```bash
cp .env.example .env
```

Edite `.env` e preencha `TYPESAFE_API_KEY` com a **sua** chave. Nenhuma chave é distribuída com o
projeto. O arquivo é ignorado pelo Git e não é copiado para a imagem: a chave só é lida na hora da
execução.

### 4. Rodar o experimento

Cada cenário é uma chamada paga à API. Teste primeiro com poucos cenários (`--limit` vale para todos os comandos, exceto
`merge-basic`):

```bash
docker compose run --rm replica toy-pro --limit 3
```

| Linha da apresentação | Comando | Chamadas |
|---|---|---|
| Java Toy, Basic | `docker compose run --rm replica toy-basic` | 20 |
| Java Toy, Pro | `docker compose run --rm replica toy-pro` | 20 |
| MergeDataset, Basic | `docker compose run --rm replica merge-basic` | 111 |
| MergeDataset, Pro | `docker compose run --rm replica merge-pro` | 111 |
| Java Toy, 3SAT (não verificado) | `docker compose run --rm replica 3sat-toy` | 20 |
| MergeDataset, 3SAT (não verificado) | `docker compose run --rm replica 3sat-merge` | 111 |
| Java Toy, Pro sem comentários ([limitação 3](#limitações-da-replicação)) | `docker compose run --rm replica toy-pro-sem-comentarios` | 20 |

Cada comando mostra TP, FN, TN, FP e as métricas ao terminar. As respostas do modelo ficam em
`saida/`. Compare com a tabela de [resultados apresentados](#resultados-apresentados).

### Modelo e variação

O contêiner pede o modelo `jev-1.14.0`, registrado nas respostas originais. Se essa versão não
estiver mais disponível, defina `TYPESAFE_DEFAULT_MODEL=jev-latest` no `.env` e registre a versão
que aparecer nas respostas. Mesmo com a mesma versão, o serviço não é determinístico (veja
[variação esperada](#variação-esperada)).

### Problemas comuns

- **Erro de permissão ao gravar em `saida/` (Linux):** acrescente seu usuário ao comando.

```bash
docker compose run --rm --user "$(id -u):$(id -g)" replica toy-pro --limit 3
```

- **Alterou código ou datasets:** reconstrua com `docker compose build`.

---

## Replicação sem Docker

Alternativa para quem prefere instalar as ferramentas na própria máquina.

### Requisitos

| Para | É preciso |
|---|---|
| Conferir os resultados | Python 3.9 ou mais novo (só a biblioteca padrão) |
| Rodar o experimento | Node.js 20 ou mais novo, npm, Bash e uma chave de API da [TypeSafe](https://docs.typesafe.ai/sdk/javascript) |
| Recorte por AST (extra) | Java 17 ou mais novo |
| Compilar os slides | [Overleaf](https://www.overleaf.com) ou [Tectonic](https://tectonic-typesetting.github.io) |

Linux ou macOS. No Windows, use o WSL (há pastas de cenário com nomes longos).

### Passo 1. Clonar

```bash
git clone https://github.com/IN0977-TAES-I/project_ideia.git
cd project_ideia
```

### Passo 2. Conferir os resultados sem usar a API

```bash
python3 scripts/conferir_resultados.py
```

O script recalcula TP, FN, TN, FP e as métricas a partir das respostas brutas. A saída esperada
tem quatro linhas `[OK]`, duas linhas `[SEM DADOS]` (3SAT) e `Divergências: 0`.

**Critério de acerto:** a classe escolhida é a correta **e** a probabilidade dela é maior ou igual
a 0,7 (acaso de 0,5 mais um incremento de 0,2). Qualquer outro caso, inclusive erro da API, conta
como erro.

### Passo 3. Preparar o ambiente

```bash
cd experimento
npm ci
cp .env.example .env
```

Edite `experimento/.env` e informe a sua `TYPESAFE_API_KEY`. O arquivo é ignorado pelo Git.
Cada cenário é uma chamada paga à API.

Para testar com poucos cenários, acrescente `--limit 3` a um comando `./run.sh`.

### Passo 4. Rodar o experimento

Os comandos abaixo partem da pasta `experimento/`.

#### Java Toy, Basic (20 chamadas)

```bash
./run.sh --language java --datasets-dir ../datasets/toy --results-dir results/replica/toy-basic
```

```bash
python3 ../scripts/conferir_resultados.py --avaliar results/replica/toy-basic/java/interference_qwen_java_toy_dataset results/replica/toy-basic/java/no-interference_qwen_java_toy_dataset
```

#### Java Toy, Pro (20 chamadas)

```bash
./run.sh --prompt pro --language java --datasets-dir ../datasets/toy --results-dir results/replica/toy-pro
```

```bash
python3 ../scripts/conferir_resultados.py --avaliar results/replica/toy-pro/java/interference_qwen_java_toy_dataset results/replica/toy-pro/java/no-interference_qwen_java_toy_dataset
```

#### MergeDataset, Basic (111 chamadas)

Usa os scripts originais de `code/mergedataset/basic/`. O comando já mostra as métricas no final.

```bash
../scripts/rodar_basic_merge.sh
```

#### MergeDataset, Pro (111 chamadas)

```bash
./run.sh --prompt pro --clean --language java --name-template "{kind}_reduced_mergedataset" --datasets-dir ../datasets/merge-111 --results-dir results/replica/merge-pro
```

```bash
python3 ../scripts/conferir_resultados.py --avaliar results/replica/merge-pro/java/interference_reduced_mergedataset results/replica/merge-pro/java/no-interference_reduced_mergedataset
```

`--clean` remove comentários, `package` e `import` antes de montar o prompt.

#### 3SAT (replicação não verificada)

A configuração exata das execuções EXP-032 e EXP-037 não ficou registrada. O candidato mais
próximo neste repositório é `run_3sat.ts` com o prompt
[`v1_faithful`](experimento/prompt/pro-3sat/v1_faithful.md). **Não há garantia de que ele gere os
números apresentados.**

Java Toy (20 chamadas):

```bash
./run_3sat.sh v1_faithful --name-template "{kind}_qwen_java_toy_dataset" --datasets-dir ../datasets/toy --results-dir results/replica/3sat-toy
```

```bash
python3 ../scripts/conferir_resultados.py --avaliar "results/replica/3sat-toy/v1_faithful/*_interference_qwen_java_toy_dataset.json" "results/replica/3sat-toy/v1_faithful/*_no-interference_qwen_java_toy_dataset.json"
```

MergeDataset (111 chamadas):

```bash
./run_3sat.sh v1_faithful --datasets-dir ../datasets/merge-atual --results-dir results/replica/3sat-merge
```

```bash
python3 ../scripts/conferir_resultados.py --avaliar "results/replica/3sat-merge/v1_faithful/*_interference_reduced_mergedataset.json" "results/replica/3sat-merge/v1_faithful/*_no-interference_reduced_mergedataset.json"
```

Se rodar o mesmo comando mais de uma vez, apague a pasta de saída antes: o `--avaliar` soma todos
os arquivos que casam com o padrão.

#### Variação esperada

As execuções originais usaram o modelo `jev-1.14.0`. O serviço não é determinístico e a versão do
modelo pode mudar, então probabilidades próximas de 0,7 podem trocar de lado. Como referência,
duas rodadas seguidas do Pro no MergeDataset deram 7/10/33/61 e 6/11/33/61 (TP/FN/TN/FP).

## Limitações da replicação

1. **3SAT sem respostas brutas.** Os números de EXP-032 e EXP-037 existem apenas na planilha. A
   planilha identifica a EXP-037 com `S=111`, mas as contagens somam 110 cenários.
2. **Versões diferentes do MergeDataset.** Basic usou 111 pastas (16 com e 102 sem interferência);
   Pro usou 111 (17 e 94); 3SAT soma 110. As três linhas não são diretamente comparáveis. A planilha
   rotula a EXP-006 (Basic) como `S=111`, mas as contagens e as respostas brutas somam 111.
3. **Vazamento de rótulo no Java Toy.** Os 10 arquivos `merge.java` com interferência têm
   comentários `TRAP` que descrevem o defeito; os 10 sem interferência não têm. Basic e Pro enviam
   esses comentários ao modelo. Em uma rodada adicional do Pro **sem** comentários, o resultado foi
   5/5/9/1 (respostas em `experimento/results/ablation-toy-nocomments/`). Para repetir, acrescente
   `--clean` ao comando do Java Toy Pro.
4. **Cenário 073.** Na versão de 111 pastas ele excede o limite de tokens do modelo, e o erro é
   contado como falso positivo.
5. **Tempo de resposta.** A faixa de 0,2 a 0,4 s vem das latências registradas em outras execuções
   (Basic, Pro e recorte por AST); o tempo do 3SAT não foi medido.
6. **Análise estática.** Os valores comparados (precisão 0,43, recall 0,60, F1 0,50, 17,8 s) são do
   preprint [arXiv:2310.04269](https://arxiv.org/abs/2310.04269), sobre outro conjunto de dados, e
   não são reproduzidos aqui.

## Compilar a apresentação

No Overleaf, envie o conteúdo de `apresentacao/` e compile `main.tex`. Localmente, a partir da raiz:

```bash
tectonic -X compile apresentacao/main.tex
```

## Material adicional

Fez parte da investigação, mas não entra nas tabelas finais:

- **Prompt Expert:** `experimento/code/*/expert/`.
- **Recorte por AST:** `experimento/tools/Slice.java`, prompts `pro_slice` e `v3_slice` e resultados
  em `experimento/results/pro-slice-*`.
- **Python e JavaScript:** datasets em `datasets/toy/` e resultados em `experimento/results/`.
- **Rodadas intermediárias:** outras pastas de `experimento/results/` e `experimento/report/`.

Alguns scripts em `experimento/code/` foram escritos para o Google Colab e foram alterados ao longo
do estudo; siga os comandos deste README.

## Repositórios de origem

- [jev-evaluator](https://github.com/IN0977-TAES-I/jev-evaluator) (commit `2dde58e`, mais o material
  de recorte por AST e a ablação)
- [interference_reduced_mergedataset](https://github.com/IN0977-TAES-I/interference_reduced_mergedataset)
- [no-interference_reduced_mergedataset](https://github.com/IN0977-TAES-I/no-interference_reduced_mergedataset)
- [spgroup/mergedataset](https://github.com/spgroup/mergedataset), dataset de origem (GPL-3.0)

## Referências

- Horwitz, S.; Prins, J.; Reps, T. *Integrating noninterfering versions of programs.* ACM TOPLAS, 1989.
- Jesus, G. S. de; Borba, P.; Bonifácio, R.; Oliveira, M. B. de. *Comparing static analyses for
  improved semantic conflict detection.* Automated Software Engineering, 2026.
  [doi:10.1007/s10515-025-00580-y](https://doi.org/10.1007/s10515-025-00580-y)
