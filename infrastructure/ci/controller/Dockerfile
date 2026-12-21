# Jenkins controller for local CI (TD-4). Base image pinned by tag and digest (ADR-0006).
FROM docker.io/jenkins/jenkins:2.580.3-lts-jdk25@sha256:4d85f6cf5a8939647921564952d12a5a761f32a3bc520c2f4e5c3cafa7ea660f

# The pipeline definition is read from the read-only bind mount of this repository (owned by another user).
USER root
RUN git config --system --add safe.directory '*'
USER jenkins

COPY --chown=jenkins:jenkins plugins.txt /usr/share/jenkins/ref/plugins.txt
RUN jenkins-plugin-cli --plugin-file /usr/share/jenkins/ref/plugins.txt

# Configuration as code: admin user, the agent node and the pipeline job. No setup wizard.
COPY --chown=jenkins:jenkins casc.yaml /usr/share/jenkins/casc/casc.yaml
ENV CASC_JENKINS_CONFIG=/usr/share/jenkins/casc/casc.yaml
# ALLOW_LOCAL_CHECKOUT: the job clones the read-only bind mount of this repository (file:///repo).
ENV JAVA_OPTS="-Djenkins.install.runSetupWizard=false -Dhudson.plugins.git.GitSCM.ALLOW_LOCAL_CHECKOUT=true -Xmx768m"
