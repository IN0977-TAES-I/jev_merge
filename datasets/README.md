# Datasets

Cópias exatas dos repositórios de origem, nas versões usadas no estudo. Cada pasta de cenário tem
`base`, `left`, `right` e `merge`. O rótulo vem do repositório em que o cenário está
(`interference_*` ou `no-interference_*`).

| Pasta | Cenários (com + sem) | Commit de origem (com / sem) | Usada em |
|---|---|---|---|
| `toy/` (Java) | 10 + 10 | `b58511a` / `40a39df` | Java Toy: Basic, Pro, 3SAT |
| `toy/` (Python) | 10 + 10 | `922d953` / `7a73158` | material adicional |
| `toy/` (JavaScript) | 10 + 10 | `fc9bb35` / `6e33f6f` | material adicional |
| `merge-118/` | 16 + 102 | `db7358f` / `ad5f803` | MergeDataset Basic (EXP-006) |
| `merge-111/` | 17 + 94 | `26ae1e3` / `311588a` | MergeDataset Pro (EXP-020) |
| `merge-atual/` | 17 + 94 | `4e3faca` / `4e8b773` | recorte por AST; tentativa de replicar o 3SAT |

Os repositórios de origem estão em `https://github.com/IN0977-TAES-I/`.

- **Java Toy, Python e JavaScript:** cenários sintéticos gerados com o LLM Qwen.
- **MergeDataset reduzido:** derivado de [spgroup/mergedataset](https://github.com/spgroup/mergedataset),
  recortado por método. O rótulo corresponde à coluna *Locally Observable Interference* do dataset
  de origem. A licença do dataset de origem (GPL-3.0) está em
  [`LICENSE-mergedataset-GPLv3`](LICENSE-mergedataset-GPLv3).
