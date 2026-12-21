# Jenkins inbound agent for local CI (TD-4). Base image pinned by tag and digest (ADR-0006).
# Already provides JDK 25 (Temurin 25.0.5.1), git and curl; adds only unzip, which the Maven wrapper needs
# to verify and unpack its checksum-pinned Maven zip.
FROM docker.io/jenkins/inbound-agent:3398.v6017b_7079644-1-jdk25@sha256:347facce94e4964de97e31a73bdeb70357c9360ff535a21d93d1e206c8210fff

USER root
RUN apt-get update \
    && apt-get install -y --no-install-recommends unzip \
    && rm -rf /var/lib/apt/lists/* \
    # /repo is a bind mount owned by another user; let git read it.
    && git config --system --add safe.directory '*'
COPY connect.sh /usr/local/bin/connect.sh
ENTRYPOINT ["/usr/local/bin/connect.sh"]
