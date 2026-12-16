FROM jenkins/jenkins:lts-jdk21

RUN jenkins-plugin-cli --plugins workflow-aggregator
COPY startup.groovy /usr/share/jenkins/ref/init.groovy.d/rideshare.groovy.override
