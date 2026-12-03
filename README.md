# Subly

Gerenciador de assinaturas Android, local-first e de código aberto.

## Requisitos
- Android Studio Ladybug ou mais recente
- JDK 17
- Android SDK 35

## Abrir
1. Extraia o projeto.
2. Abra a pasta `Subly` no Android Studio.
3. Aguarde a sincronização do Gradle.
4. Execute no emulador ou dispositivo Android.

## O que já está incluído
- Kotlin, Jetpack Compose e Material 3
- Banco de dados local Room
- Cadastro, edição e exclusão de assinaturas
- Ciclos mensal, anual e personalizado em dias
- Categorias, moeda, valor e próxima cobrança
- Resumo mensal, anual e total de assinaturas ativas
- Histórico local de pagamentos registrados
- Notificações locais antes do vencimento
- Exportação e restauração de backup JSON pelo seletor de arquivos
- Tema claro, escuro e conforme o sistema
- Ícone/logo escolhido pelo usuário a partir do dispositivo

## Privacidade
Os dados são armazenados localmente. O app não exige conta, servidor, sincronização ou publicidade.
O recurso de seleção de logo usa imagens escolhidas pelo usuário; busca universal automática de logos não foi incluída,
pois depende de provedores externos, disponibilidade de rede e licenças de uso das imagens.

## Compilar
O workflow do GitHub Actions usa checkout padrão e JDK 17. Crie o repositório GitHub com o algoritmo **SHA-1** (padrão).

## Interface
- Layout com espaçamento consistente entre seções e superfícies arredondadas
- Tema claro/escuro nas Configurações
- Backup e restauração nas Configurações
- Barra de status e navegação adaptadas ao tema
- Transições suaves entre telas e indicadores proporcionais por categoria

O workflow do GitHub Actions publica o APK de depuração em Artifacts como `Subly-APK`.
