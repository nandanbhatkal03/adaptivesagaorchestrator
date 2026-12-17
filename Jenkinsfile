// CI pipeline. NOT YET RUN: no Jenkins instance in the development environment (docs/tech-debt.md TD-4).
// The agent needs JDK 25 and a Docker-API-compatible container runtime for Testcontainers.
pipeline {
    agent any

    options {
        timestamps()
        timeout(time: 30, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '20'))
    }

    stages {
        stage('Build and test') {
            steps {
                // Unit, ArchUnit, contract (common-contracts) and Testcontainers integration tests,
                // plus Spotless check, enforcer rules and the JaCoCo coverage gate.
                sh './mvnw -B -ntp clean verify'
            }
        }
    }

    post {
        always {
            junit allowEmptyResults: true,
                  testResults: '**/target/surefire-reports/*.xml, **/target/failsafe-reports/*.xml'
            archiveArtifacts allowEmptyArchive: true, artifacts: '**/target/site/jacoco/jacoco.xml'
        }
    }
}
