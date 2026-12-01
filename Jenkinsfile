// Configure build parameters and concurrent-build policy in the Jenkins job.
def deployBranch = params.DEPLOY_BRANCH ?: 'main'

def runDeployCommand(String command) {
    withCredentials([file(
        credentialsId: 'aibook-production-env',
        variable: 'AIBOOK_ENV_FILE'
    )]) {
        sh command
    }
}

timestamps {
    node {
        withEnv([
            'APP_NAME=aibook',
            'COMPOSE_PROJECT_NAME=aibook',
            'PREVIOUS_IMAGES_FILE=.aibook-previous-images',
            "NPM_REGISTRY=${params.NPM_REGISTRY ?: ''}",
            "NAS_HOST=${params.NAS_HOST ?: '192.168.31.155'}",
            "FRONTEND_PORT=${params.FRONTEND_PORT ?: '8291'}",
            "BACKEND_PORT=${params.BACKEND_PORT ?: '8292'}"
        ]) {
            boolean deploymentStarted = false
            try {
                try {
                    timeout(time: 45, unit: 'MINUTES') {
                        stage('Checkout') {
                            timeout(time: 10, unit: 'MINUTES') {
                                retry(3) {
                                    echo "正在从 GitHub 检出 ${deployBranch}；连接失败时最多自动重试 3 次。"
                                    deleteDir()
                                    git branch: deployBranch, url: 'git@github.com:beishan/aibook.git'
                                }
                            }
                            def shortCommit = sh(
                                script: 'git rev-parse --short=12 HEAD',
                                returnStdout: true
                            ).trim()
                            def appVersion = sh(
                                script: '''awk -F '"' '/"version"[[:space:]]*:/ { print $4; exit }' frontend/package.json''',
                                returnStdout: true
                            ).trim()
                            if (!(appVersion ==~ /\d+\.\d+\.\d+/)) {
                                error "frontend/package.json 中的应用版本号无效：${appVersion ?: '空'}"
                            }
                            def commitSubject = sh(
                                script: 'git log -1 --pretty=%s',
                                returnStdout: true
                            ).trim().replaceAll(/\s+/, ' ')
                            def maxTitleLength = 48
                            def abbreviatedSubject = commitSubject.length() > maxTitleLength
                                ? "${commitSubject.take(maxTitleLength)}…"
                                : commitSubject
                            if (!abbreviatedSubject) {
                                abbreviatedSubject = shortCommit
                            }
                            env.APP_VERSION = appVersion
                            env.RELEASE_TAG = "${appVersion}-${env.BUILD_NUMBER}-${shortCommit}"
                            env.BACKEND_IMAGE = "aibook-backend:${env.RELEASE_TAG}"
                            env.FRONTEND_IMAGE = "aibook-frontend:${env.RELEASE_TAG}"
                            currentBuild.displayName = "#${env.BUILD_NUMBER} ${abbreviatedSubject}"
                            currentBuild.description = "分支 ${deployBranch} · 版本 ${appVersion} · 提交 ${shortCommit}"
                        }

                        stage('Validate') {
                            runDeployCommand('./scripts/deploy.sh validate "$AIBOOK_ENV_FILE"')
                        }

                        if (!params.SKIP_TESTS) {
                            stage('Backend Test') {
                                try {
                                    runDeployCommand('./scripts/deploy.sh test "$AIBOOK_ENV_FILE"')
                                } finally {
                                    sh 'docker image rm "aibook-backend-test:${RELEASE_TAG}" >/dev/null 2>&1 || true'
                                }
                            }
                        }

                        stage('Build Images') {
                            runDeployCommand('./scripts/deploy.sh build "$AIBOOK_ENV_FILE"')
                        }

                        stage('Deploy') {
                            deploymentStarted = true
                            runDeployCommand('./scripts/deploy.sh deploy "$AIBOOK_ENV_FILE" "$PREVIOUS_IMAGES_FILE"')
                        }

                        stage('Public Health Check') {
                            sh '''
                                set -eu

                                check_url() {
                                    name="$1"
                                    url="$2"
                                    attempt=1

                                    while [ "$attempt" -le 20 ]; do
                                        echo "${name} health check ${attempt}/20: ${url}"
                                        status="$(curl -sS -o /dev/null -w '%{http_code}' \
                                            --connect-timeout 5 --max-time 10 "${url}" || true)"
                                        if [ "${status}" = "200" ]; then
                                            echo "${name} health check passed."
                                            return 0
                                        fi
                                        echo "${name} returned ${status:-curl-error}; retrying in 5s."
                                        sleep 5
                                        attempt=$((attempt + 1))
                                    done

                                    echo "${name} health check failed."
                                    return 1
                                }

                                check_url backend "http://${NAS_HOST}:${BACKEND_PORT}/actuator/health"
                                check_url frontend "http://${NAS_HOST}:${FRONTEND_PORT}/"
                            '''
                        }
                    }
                } catch (Exception failure) {
                    if (deploymentStarted && fileExists(env.PREVIOUS_IMAGES_FILE)) {
                        runDeployCommand('./scripts/rollback.sh "$AIBOOK_ENV_FILE" "$PREVIOUS_IMAGES_FILE" || true')
                    }
                    throw failure
                }

                runDeployCommand('./scripts/deploy.sh cleanup "$AIBOOK_ENV_FILE"')
                echo "aibook ${env.RELEASE_TAG} 构建和部署成功。"
            } finally {
                deleteDir()
            }
        }
    }
}
