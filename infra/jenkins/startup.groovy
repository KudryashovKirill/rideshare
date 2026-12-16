import hudson.model.Cause
import hudson.model.CauseAction
import hudson.security.FullControlOnceLoggedInAuthorizationStrategy
import hudson.security.HudsonPrivateSecurityRealm
import hudson.security.SecurityRealm
import jenkins.model.Jenkins
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition
import org.jenkinsci.plugins.workflow.job.WorkflowJob

import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.security.SecureRandom
import java.util.logging.Logger

def jenkins = Jenkins.get()
def logger = Logger.getLogger('rideshare.jenkins')

if (jenkins.securityRealm == SecurityRealm.NO_AUTHENTICATION) {
    def passwordFile = jenkins.rootDir.toPath().resolve('secrets/rideshare-admin-password')
    if (Files.notExists(passwordFile)) {
        byte[] random = new byte[24]
        new SecureRandom().nextBytes(random)
        Files.createDirectories(passwordFile.parent)
        Files.createFile(passwordFile, PosixFilePermissions.asFileAttribute(
            PosixFilePermissions.fromString('rw-------')
        ))
        Files.writeString(passwordFile, Base64.urlEncoder.withoutPadding().encodeToString(random))
    }

    def realm = new HudsonPrivateSecurityRealm(false)
    realm.createAccount('admin', Files.readString(passwordFile))
    jenkins.setSecurityRealm(realm)
    def authorization = new FullControlOnceLoggedInAuthorizationStrategy()
    authorization.setAllowAnonymousRead(false)
    jenkins.setAuthorizationStrategy(authorization)
    jenkins.save()
}

def script = new File('/rideshare-source/Jenkinsfile').getText('UTF-8')
def job = jenkins.getItemByFullName('rideshare-build', WorkflowJob) ?:
    jenkins.createProject(WorkflowJob, 'rideshare-build')
if (!(job.definition instanceof CpsFlowDefinition) || job.definition.script != script) {
    job.setDefinition(new CpsFlowDefinition(script, true))
    job.setDescription('Builds the local Rideshare checkout whenever Jenkins starts.')
    job.save()
}

def build = job.scheduleBuild2(0, new CauseAction(new Cause.LegacyCodeCause()))
if (build != null) {
    logger.info('Scheduled rideshare-build on Jenkins startup.')
} else {
    logger.warning('Jenkins startup did not add rideshare-build to the queue.')
}
