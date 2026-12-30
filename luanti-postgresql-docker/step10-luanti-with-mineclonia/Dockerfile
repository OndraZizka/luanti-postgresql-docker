FROM lscr.io/linuxserver/luanti:5.18.1 AS luanti-mineclonia

RUN apk upgrade --no-cache

# Ensure the build fails if any RUN command fails
SHELL ["/bin/bash", "-o", "pipefail", "-c"]

# 0.125.0
ARG minecloniaUrl=https://content.luanti.org/packages/ryvnf/mineclonia/releases/40325/download/

RUN wget -O mineclonia.zip $minecloniaUrl && \
    mkdir -p /config/.minetest/ && \
    unzip mineclonia.zip -d /config/.minetest/games/ && \
    rm mineclonia.zip
