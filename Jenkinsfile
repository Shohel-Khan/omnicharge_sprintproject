pipeline {
    agent any

    tools {
        maven 'Maven-3.9'
        jdk 'JDK-17'
    }

    environment {
        SONAR_HOST_URL = 'http://localhost:9000'
        SONAR_TOKEN = credentials('sonarqube-token')
    }

    stages {

        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Build All Services') {
            parallel {
                stage('User Service') {
                    steps {
                        dir('user-service') {
                            bat 'mvn clean package -DskipTests -B'
                        }
                    }
                }
                stage('Operator Service') {
                    steps {
                        dir('operator-service') {
                            bat 'mvn clean package -DskipTests -B'
                        }
                    }
                }
                stage('Recharge Service') {
                    steps {
                        dir('recharge-service') {
                            bat 'mvn clean package -DskipTests -B'
                        }
                    }
                }
                stage('Payment Service') {
                    steps {
                        dir('payment-service') {
                            bat 'mvn clean package -DskipTests -B'
                        }
                    }
                }
                stage('Notification Service') {
                    steps {
                        dir('notification-service') {
                            bat 'mvn clean package -DskipTests -B'
                        }
                    }
                }
            }
        }

        stage('Unit Tests') {
            parallel {
                stage('Test - User') {
                    steps {
                        dir('user-service') {
                            bat 'mvn test -B'
                        }
                    }
                    post {
                        always {
                            junit 'user-service/target/surefire-reports/*.xml'
                        }
                    }
                }
                stage('Test - Operator') {
                    steps {
                        dir('operator-service') {
                            bat 'mvn test -B'
                        }
                    }
                }
                stage('Test - Payment') {
                    steps {
                        dir('payment-service') {
                            bat 'mvn test -B'
                        }
                    }
                }
                stage('Test - Recharge') {
                    steps {
                        dir('recharge-service') {
                            bat 'mvn test -B'
                        }
                    }
                }
                stage('Test - Notification') {
                    steps {
                        dir('notification-service') {
                            bat 'mvn test -B'
                        }
                    }
                }
            }
        }

        stage('SonarQube Analysis') {
            steps {
                withSonarQubeEnv('SonarQube') {
                    bat "mvn sonar:sonar -Dsonar.host.url=${SONAR_HOST_URL} -Dsonar.token=${SONAR_TOKEN}"
                }
            }
        }

        stage('Docker Build') {
            steps {
                bat 'docker-compose build'
            }
        }

        stage('Deploy') {
            steps {
                bat 'docker-compose up -d'
            }
        }
    }

    post {
        success {
            echo 'OmniCharge pipeline completed successfully.'
        }
        failure {
            echo 'OmniCharge pipeline failed. Check logs for details.'
        }
    }
}
