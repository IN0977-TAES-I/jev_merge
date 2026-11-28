# Ambiente de replicação do experimento (Node, Python e Java no mesmo contêiner).
# A chave da API NÃO entra na imagem: ela é passada só na hora de executar.
FROM node:22-bookworm-slim@sha256:be979e5523c76fa4d5ca4ebd3099078f220aa47ec39c48ad5b5df9314debd6eb

# python3: conferência dos resultados; JDK 17: recorte por AST (material adicional);
# diffutils: usado pelo run_3sat.ts
RUN apt-get update \
 && apt-get install -y --no-install-recommends python3 openjdk-17-jdk-headless diffutils ca-certificates \
 && rm -rf /var/lib/apt/lists/*

WORKDIR /projeto/experimento

# Dependências travadas pelo package-lock.json
COPY experimento/package.json experimento/package-lock.json ./
RUN npm ci --no-audit --no-fund && npm cache clean --force

COPY experimento/ ./
COPY datasets/ /projeto/datasets/
COPY scripts/ /projeto/scripts/

# Única pasta em que o contêiner escreve
RUN mkdir -p results/replica && chown node:node results/replica

USER node
ENTRYPOINT ["/projeto/scripts/replicar.sh"]
CMD ["resultados"]
