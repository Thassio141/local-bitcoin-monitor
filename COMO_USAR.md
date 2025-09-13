# Como Usar o Bitcoin Price Monitor

## 🚀 Início Rápido

### Opção 1: Script Automático (Mais Fácil)
```bash
# Execute o script
start_bitcoin_monitor.bat
```

### Opção 2: Manual
```bash
# 1. Compile o projeto
.\mvnw clean compile

# 2. Inicie a coleta de dados (deixe rodando)
.\mvnw exec:java -Dexec.mainClass=br.com.bitcoingraph.service.BtcRealtimeBinance

# 3. Em outro terminal, inicie a interface gráfica
.\mvnw javafx:run
```

## 📊 O que você verá

### Aplicação JavaFX
- **Janela principal** com dois gráficos de linha
- **Gráfico superior**: Bitcoin em USD (BTC/USD)
- **Gráfico inferior**: Bitcoin em BRL (BTC/BRL)
- **Status**: Última atualização e preços atuais
- **Atualização**: Automática a cada 30 segundos

### Arquivos JSON Gerados
- `btc_usd_data.json`: Histórico de preços em dólares
- `btc_brl_data.json`: Histórico de preços em reais

## 🔧 Requisitos
- Java 17+
- Conexão com internet

## ❓ Problemas Comuns

### "JavaFX não encontrado"
- Certifique-se de usar Java 17+ 
- As dependências JavaFX estão incluídas no projeto

### "Erro de compilação"
```bash
# Limpe e recompile
.\mvnw clean compile
```

### "Sem dados nos gráficos"
- Aguarde alguns minutos para os dados serem coletados
- Verifique se o processo de coleta está rodando
- Os arquivos JSON devem aparecer na pasta do projeto

## 💡 Dicas
- Deixe o processo de coleta rodando em background
- A interface gráfica pode ser fechada e reaberta a qualquer momento
- Os dados ficam salvos nos arquivos JSON mesmo após fechar a aplicação
