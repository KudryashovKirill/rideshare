pipeline {
    agent any

    options {
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '10'))
    }

    stages {
        stage('Copy sources') {
            steps {
                deleteDir()
                sh '''#!/usr/bin/env bash
set -euo pipefail

source_dir=/rideshare-source
git -c safe.directory="$source_dir" -C "$source_dir" ls-files -z \\
    --cached --others --exclude-standard -- . \\
    ':(exclude)runtime-logs/**' ':(exclude,glob)**/allure-results/**' |
while IFS= read -r -d '' path; do
    if [[ -f "$source_dir/$path" || -L "$source_dir/$path" ]]; then
        printf '%s\\0' "$path"
    fi
done |
tar -C "$source_dir" --null --no-recursion -T - -cf - |
tar -xf -

test -f rideshare-api-contract/pom.xml
'''
            }
        }

        stage('Build with Maven') {
            steps {
                sh 'sh ./mvnw -B -ntp clean verify'
            }
            post {
                always {
                    archiveArtifacts artifacts: '**/target/surefire-reports/TEST-*.xml', allowEmptyArchive: true
                }
            }
        }

        stage('Archive JARs') {
            steps {
                archiveArtifacts artifacts: '**/target/*.jar', fingerprint: true
            }
        }
    }
}
