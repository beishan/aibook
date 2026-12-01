pipeline {
    agent any

    options {
        disableConcurrentBuilds()
        // 避免 Declarative Pipeline 在命名阶段前再次检出；GitHub 抖动应落在可见的 Checkout 阶段内。
        skipDefaultCheckout(true)
        timestamps()
        timeout(time: 45, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '20'))
    }

    parameters {
        gitParameter(
            name: 'DEPLOY_BRANCH',
            type: 'PT_BRANCH',
            branchFilter: 'origin/(.+)',
            defaultValue: 'main',
            selectedValue: 'DEFAULT',
            sortMode: 'ASCENDING',
            quickFilterEnabled: true,
            description: '选择要构建并部署到当前 NAS 实例的 GitHub 分支'
        )
        string(name: 'NAS_HOST', defaultValue: '192.168.31.155', description: '飞牛 NAS 局域网 IP 或域名')
        string(name: 'FRONTEND_PORT', defaultValue: '8291', description: '前端对外端口')
        string(name: 'BACKEND_PORT', defaultValue: '8292', description: '后端对外端口')
        string(name: 'BOOKS_PATH', defaultValue: '/vol1/1000/books', description: '主书库路径，映射到 /scanfolder')
        string(name: 'BACKUP_PATH', defaultValue: '/vol1/1000/books/backup', description: '数据库与文件备份目录（NAS 宿主机物理路径）')
        string(name: 'BACKUP_GID', defaultValue: '1001', description: '备份目录所属用户组 GID，需对该目录有写入权限')
        string(name: 'BOOKS_GID', defaultValue: '1001', description: '主书库目录所属用户组 GID')
        text(
            name: 'BOOKS_MOUNTS',
            defaultValue: params.BOOKS_MOUNTS ?: '',
            description: '附加书库，每行：宿主机绝对路径:/scanfolder/子目录[:ro|rw]；默认 ro，沿用上次构建输入'
        )
        booleanParam(
            name: 'AUTO_AUTHORIZE_BOOKS',
            defaultValue: false,
            description: '为附加书库目录的所属组递归授权读取及进入权限，并设置默认 ACL；会修改 NAS 文件权限'
        )
        string(
            name: 'BOOKS_GIDS',
            defaultValue: params.BOOKS_GIDS ?: '',
            description: '附加书库所需的数字 GID，多个值使用逗号分隔；沿用上次构建输入'
        )
        string(
            name: 'FONTS_PATH',
            defaultValue: '/vol1/1000/books/fonts',
            description: '可选主字体目录宿主机路径；配置后只读映射到 /fontfolder'
        )
        string(
            name: 'FONTS_GID',
            defaultValue: '1001',
            description: '主字体目录所属用户组 GID；配置 FONTS_PATH 时必填'
        )
        text(
            name: 'FONT_MOUNTS',
            defaultValue: '',
            description: '可选附加字体目录，每行：宿主机绝对路径:/fontfolder/子目录[:ro]；始终只读'
        )
        string(
            name: 'FONT_GIDS',
            defaultValue: '',
            description: '附加字体目录所需的数字 GID，多个值使用逗号分隔'
        )
        string(
            name: 'NPM_REGISTRY',
            defaultValue: '',
            description: '前端构建 npm 源；留空沿用 Secret file 配置，否则使用官方源；可填写可信镜像源地址'
        )
        booleanParam(name: 'SKIP_TESTS', defaultValue: false, description: '紧急部署时跳过后端测试')
    }

    environment {
        APP_NAME = 'aibook'
        NPM_REGISTRY = "${params.NPM_REGISTRY ?: ''}"
        COMPOSE_PROJECT_NAME = 'aibook'
        BACKUP_PATH = "${params.BACKUP_PATH}"
        BACKUP_GID = "${params.BACKUP_GID}"
        PRODUCTION_ENV_CREDENTIAL_ID = 'aibook-production-env'
        PREVIOUS_IMAGES_FILE = '.aibook-previous-images'
    }

    stages {
        stage('Checkout') {
            options {
                timeout(time: 10, unit: 'MINUTES')
            }
            steps {
                retry(3) {
                    echo "正在从 GitHub 检出 ${params.DEPLOY_BRANCH ?: 'main'}；连接失败时最多自动重试 3 次。"
                    deleteDir()
                    git branch: (params.DEPLOY_BRANCH ?: 'main'), url: 'git@github.com:beishan/aibook.git'
                }
                script {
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
                    currentBuild.description = "分支 ${params.DEPLOY_BRANCH ?: 'main'} · 版本 ${appVersion} · 提交 ${shortCommit}"
                }
            }
        }

        stage('Validate') {
            steps {
                withCredentials([file(
                    credentialsId: env.PRODUCTION_ENV_CREDENTIAL_ID,
                    variable: 'AIBOOK_ENV_FILE'
                )]) {
                    sh './scripts/deploy.sh validate "$AIBOOK_ENV_FILE"'
                }
            }
        }

        stage('Backend Test') {
            when {
                expression { !params.SKIP_TESTS }
            }
            steps {
                withCredentials([file(
                    credentialsId: env.PRODUCTION_ENV_CREDENTIAL_ID,
                    variable: 'AIBOOK_ENV_FILE'
                )]) {
                    sh './scripts/deploy.sh test "$AIBOOK_ENV_FILE"'
                }
            }
            post {
                always {
                    sh 'docker image rm "aibook-backend-test:${RELEASE_TAG}" >/dev/null 2>&1 || true'
                }
            }
        }

        stage('Build Images') {
            steps {
                withCredentials([file(
                    credentialsId: env.PRODUCTION_ENV_CREDENTIAL_ID,
                    variable: 'AIBOOK_ENV_FILE'
                )]) {
                    sh './scripts/deploy.sh build "$AIBOOK_ENV_FILE"'
                }
            }
        }

        stage('Deploy') {
            steps {
                withCredentials([file(
                    credentialsId: env.PRODUCTION_ENV_CREDENTIAL_ID,
                    variable: 'AIBOOK_ENV_FILE'
                )]) {
                    sh './scripts/deploy.sh deploy "$AIBOOK_ENV_FILE" "$PREVIOUS_IMAGES_FILE"'
                }
            }
        }

        stage('Public Health Check') {
            steps {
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
    }

    post {
        success {
            withCredentials([file(
                credentialsId: env.PRODUCTION_ENV_CREDENTIAL_ID,
                variable: 'AIBOOK_ENV_FILE'
            )]) {
                sh './scripts/deploy.sh cleanup "$AIBOOK_ENV_FILE"'
            }
            echo "aibook ${env.RELEASE_TAG} 构建和部署成功。"
        }
        failure {
            script {
                if (fileExists(env.PREVIOUS_IMAGES_FILE)) {
                    withCredentials([file(
                        credentialsId: env.PRODUCTION_ENV_CREDENTIAL_ID,
                        variable: 'AIBOOK_ENV_FILE'
                    )]) {
                        sh './scripts/rollback.sh "$AIBOOK_ENV_FILE" "$PREVIOUS_IMAGES_FILE" || true'
                    }
                }
            }
            echo 'aibook 构建或部署失败，已执行可用的自动回滚。'
        }
        cleanup {
            cleanWs()
        }
    }
}
