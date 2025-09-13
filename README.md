# Bitcoin Price Monitor - JavaFX Desktop

Um sistema de monitoramento em tempo real do preço do Bitcoin em Dólares Americanos (USD) e Reais Brasileiros (BRL), com aplicação desktop JavaFX e gráficos de linha interativos.

## Funcionalidades

- ✅ Coleta de dados em tempo real da Binance para BTC/USD e BTC/BRL
- ✅ Salvamento automático dos dados em arquivos JSON a cada 30 segundos
- ✅ Aplicação desktop JavaFX com gráficos de linha em tempo real
- ✅ Atualização automática dos gráficos a cada 30 segundos
- ✅ Interface gráfica local (sem necessidade de navegador)
- ✅ Histórico de preços com timestamp, data e hora
- ✅ Limitação automática de dados (últimos 1000 registros)

## Estrutura dos Dados

Os dados são salvos em dois arquivos JSON:

### btc_usd_data.json
```json
{
  "data": [
    {
      "price": "45000.00",
      "timestamp": "2024-01-15 14:30:00",
      "date": "2024-01-15",
      "time": "14:30:00"
    }
  ]
}
```

### btc_brl_data.json
```json
{
  "data": [
    {
      "price": "225000.00",
      "timestamp": "2024-01-15 14:30:00",
      "date": "2024-01-15",
      "time": "14:30:00"
    }
  ]
}
```

## Como Usar

### Método 1: Script Automático (Recomendado)
1. Execute o arquivo `start_bitcoin_monitor.bat`
2. Aguarde a compilação e inicialização
3. A aplicação JavaFX será aberta automaticamente

### Método 2: Manual
1. Compile o projeto:
   ```bash
   .\mvnw clean compile
   ```

2. Inicie a coleta de dados (em um terminal):
   ```bash
   .\mvnw exec:java -Dexec.mainClass=br.com.bitcoingraph.service.BtcRealtimeBinance
   ```

3. Inicie a aplicação JavaFX (em outro terminal):
   ```bash
   .\mvnw javafx:run
   ```

## Interface Desktop

A aplicação JavaFX inclui:
- **Gráfico BTC/USD**: Linha mostrando a evolução do preço em dólares americanos
- **Gráfico BTC/BRL**: Linha mostrando a evolução do preço em reais brasileiros
- **Atualização automática**: Os gráficos são atualizados a cada 30 segundos
- **Status em tempo real**: Mostra a última atualização e preços atuais
- **Interface local**: Não precisa de navegador, roda como aplicação desktop

## Arquivos Gerados

- `btc_usd_data.json`: Dados históricos do Bitcoin em USD
- `btc_brl_data.json`: Dados históricos do Bitcoin em BRL

## Requisitos

- Java 17 ou superior
- JavaFX (incluído nas dependências)
- Maven (incluído no projeto)
- Conexão com a internet (para acessar a API da Binance)

## Tecnologias Utilizadas

- **Java 17**: Linguagem principal
- **JavaFX**: Interface gráfica desktop
- **OkHttp**: Cliente HTTP para WebSocket
- **Jackson**: Processamento de JSON
- **Maven**: Gerenciamento de dependências

## Estrutura do Projeto

```
src/main/java/br/com/bitcoingraph/
├── BitcoinGraphApp.java                    # Aplicação JavaFX principal
└── service/
    ├── BtcRealtimeBinance.java            # Coleta de dados em tempo real
    └── MoneyRequest.java                  # Modelo de dados (existente)
```

## Notas Importantes

- Os dados são coletados continuamente enquanto o programa estiver rodando
- O sistema mantém apenas os últimos 1000 registros para otimizar performance
- Os gráficos são atualizados automaticamente a cada 30 segundos
- A aplicação JavaFX roda localmente, sem necessidade de navegador
- Para melhor performance, mantenha ambos os processos (coleta e interface) rodando simultaneamente

![img.png](img.png)


![img_1.png](img_1.png)
