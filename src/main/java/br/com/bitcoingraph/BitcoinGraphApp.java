package br.com.bitcoingraph;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.VBox;
import javafx.scene.layout.HBox;
import javafx.scene.input.MouseEvent;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.Stage;
import javafx.concurrent.Task;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.*;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class BitcoinGraphApp extends Application {
    
    private static final String BRL_FILE = "btc_brl_data.json";
    private static final String USD_FILE = "btc_usd_data.json";
    private static final String WS_URL_BRL = "wss://stream.binance.com:9443/ws/btcbrl@trade";
    private static final String WS_URL_USD = "wss://stream.binance.com:9443/ws/btcusdt@trade";
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final DecimalFormat DECIMAL_FORMAT = new DecimalFormat("#,##0.00");
    
    private LineChart<Number, Number> usdChart;
    private LineChart<Number, Number> brlChart;
    private XYChart.Series<Number, Number> usdSeries;
    private XYChart.Series<Number, Number> brlSeries;
    private Label statusLabel;
    private Label pricesLabel;
    private Label variationLabel;
    private Label titleLabel;
    private ToggleButton themeToggle;
    private VBox root;
    private boolean isDarkTheme = false;
    
    private ScheduledExecutorService scheduler;
    private ScheduledExecutorService dataCollectorScheduler;
    private OkHttpClient client;
    private WebSocket usdWebSocket;
    private WebSocket brlWebSocket;
    private String lastBtcBrlPrice = "0";
    private String lastBtcUsdPrice = "0";
    private int timeIndex = 0;
    
    // Dados para tooltips
    private java.util.List<String> usdTimestamps = new java.util.ArrayList<>();
    private java.util.List<String> brlTimestamps = new java.util.ArrayList<>();

    @Override
    public void start(Stage primaryStage) {
        // Configurar locale para português brasileiro
        Locale.setDefault(new Locale("pt", "BR"));
        
        primaryStage.setTitle("Bitcoin Price Monitor - Tempo Real");
        primaryStage.setResizable(true);
        
        // Definir ícone da janela
        try {
            Image windowIcon = new Image(getClass().getResourceAsStream("/images/Bitcoin.svg.png"));
            primaryStage.getIcons().add(windowIcon);
        } catch (Exception e) {
            System.out.println("Não foi possível carregar o ícone da janela: " + e.getMessage());
        }
        
        // Criar gráfico USD
        NumberAxis xAxisUsd = new NumberAxis();
        NumberAxis yAxisUsd = new NumberAxis();
        xAxisUsd.setLabel("Tempo (minutos)");
        yAxisUsd.setLabel("Preço (USD)");
        yAxisUsd.setAutoRanging(true);
        yAxisUsd.setMinorTickCount(4);
        yAxisUsd.setTickUnit(100); // Unidade de 100 USD
        xAxisUsd.setMinorTickCount(1);
        xAxisUsd.setTickUnit(1); // Unidade de 1 minuto
        
        usdChart = new LineChart<>(xAxisUsd, yAxisUsd);
        usdChart.setTitle("Bitcoin em Dólares (BTC/USD)");
        usdChart.setPrefHeight(350);
        usdChart.setCreateSymbols(true);
        usdChart.setAnimated(true);
        usdChart.setLegendVisible(true);
        
        usdSeries = new XYChart.Series<>();
        usdSeries.setName("BTC/USD");
        usdChart.getData().add(usdSeries);
        
        // Configurar estilo da linha USD
        usdSeries.getNode().setStyle("-fx-stroke: #2E8B57; -fx-stroke-width: 2px;");
        
        // Criar gráfico BRL
        NumberAxis xAxisBrl = new NumberAxis();
        NumberAxis yAxisBrl = new NumberAxis();
        xAxisBrl.setLabel("Tempo (minutos)");
        yAxisBrl.setLabel("Preço (BRL)");
        yAxisBrl.setAutoRanging(true);
        yAxisBrl.setMinorTickCount(4);
        yAxisBrl.setTickUnit(1000); // Unidade de 1000 BRL
        xAxisBrl.setMinorTickCount(1);
        xAxisBrl.setTickUnit(1); // Unidade de 1 minuto
        
        brlChart = new LineChart<>(xAxisBrl, yAxisBrl);
        brlChart.setTitle("Bitcoin em Reais (BTC/BRL)");
        brlChart.setPrefHeight(350);
        brlChart.setCreateSymbols(true);
        brlChart.setAnimated(true);
        brlChart.setLegendVisible(true);
        
        brlSeries = new XYChart.Series<>();
        brlSeries.setName("BTC/BRL");
        brlChart.getData().add(brlSeries);
        
        // Configurar estilo da linha BRL
        brlSeries.getNode().setStyle("-fx-stroke: #DC143C; -fx-stroke-width: 2px;");
        
        // Configurar tooltips
        setupTooltips();
        
        // Labels de status
        statusLabel = new Label("Inicializando aplicação...");
        statusLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #333333;");
        
        pricesLabel = new Label("Aguardando dados...");
        pricesLabel.setStyle("-fx-font-size: 16px; -fx-text-fill: #2E8B57; -fx-font-weight: bold;");
        
        variationLabel = new Label("Variação: Calculando...");
        variationLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #666666; -fx-font-style: italic;");
        
        // Layout principal
        root = new VBox(20);
        root.setPadding(new Insets(20));
        root.setStyle("-fx-background-color: #f5f5f5;");
        
        // Cabeçalho com ícone do Bitcoin e botão de tema
        HBox headerBox = new HBox(10);
        headerBox.setAlignment(javafx.geometry.Pos.CENTER);
        
        // Botão de toggle de tema
        themeToggle = new ToggleButton("🌙 Escuro");
        themeToggle.setStyle("-fx-background-color: #2196F3; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 8px 16px;");
        themeToggle.setOnAction(e -> toggleTheme());
        
        try {
            Image bitcoinIcon = new Image(getClass().getResourceAsStream("/images/Bitcoin.svg.png"));
            ImageView iconView = new ImageView(bitcoinIcon);
            iconView.setFitHeight(40);
            iconView.setFitWidth(40);
            iconView.setPreserveRatio(true);
            
            titleLabel = new Label("Bitcoin Price Monitor - Tempo Real");
            titleLabel.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #2E8B57;");
            
            headerBox.getChildren().addAll(iconView, titleLabel, themeToggle);
        } catch (Exception e) {
            // Se não conseguir carregar o ícone, usar apenas o texto
            titleLabel = new Label("Bitcoin Price Monitor - Tempo Real");
            titleLabel.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #2E8B57;");
            headerBox.getChildren().addAll(titleLabel, themeToggle);
        }
        
        // Container para os gráficos
        VBox chartsContainer = new VBox(15);
        chartsContainer.getChildren().addAll(usdChart, brlChart);
        
        root.getChildren().addAll(
            headerBox,
            statusLabel,
            pricesLabel,
            variationLabel,
            chartsContainer
        );
        
        Scene scene = new Scene(root, 1200, 800);
        primaryStage.setScene(scene);
        primaryStage.setMinWidth(800);
        primaryStage.setMinHeight(600);
        primaryStage.show();
        
        // Inicializar arquivos JSON
        initializeJsonFiles();
        
        // Iniciar coleta de dados
        startDataCollection();
        
        // Carregar dados iniciais imediatamente
        loadData();
        
        // Iniciar atualização automática dos gráficos após 2 segundos
        scheduler = Executors.newScheduledThreadPool(1);
        scheduler.scheduleAtFixedRate(() -> {
            Platform.runLater(this::loadData);
        }, 2, 30, TimeUnit.SECONDS);
        
        // Fechar recursos ao fechar a aplicação
        primaryStage.setOnCloseRequest(e -> {
            if (scheduler != null && !scheduler.isShutdown()) {
                scheduler.shutdown();
            }
            if (dataCollectorScheduler != null && !dataCollectorScheduler.isShutdown()) {
                dataCollectorScheduler.shutdown();
            }
            if (usdWebSocket != null) {
                usdWebSocket.close(1000, null);
            }
            if (brlWebSocket != null) {
                brlWebSocket.close(1000, null);
            }
            if (client != null) {
                client.dispatcher().executorService().shutdown();
            }
            Platform.exit();
            System.exit(0);
        });
    }
    
    private void initializeJsonFiles() {
        try {
            // Inicializar arquivo BRL
            File brlFile = new File(BRL_FILE);
            if (!brlFile.exists()) {
                ObjectNode brlData = MAPPER.createObjectNode();
                brlData.set("data", MAPPER.createArrayNode());
                MAPPER.writerWithDefaultPrettyPrinter()
                    .with(com.fasterxml.jackson.core.JsonGenerator.Feature.ESCAPE_NON_ASCII)
                    .writeValue(brlFile, brlData);
            }

            // Inicializar arquivo USD
            File usdFile = new File(USD_FILE);
            if (!usdFile.exists()) {
                ObjectNode usdData = MAPPER.createObjectNode();
                usdData.set("data", MAPPER.createArrayNode());
                MAPPER.writerWithDefaultPrettyPrinter()
                    .with(com.fasterxml.jackson.core.JsonGenerator.Feature.ESCAPE_NON_ASCII)
                    .writeValue(usdFile, usdData);
            }
        } catch (IOException e) {
            System.err.println("Erro ao inicializar arquivos JSON: " + e.getMessage());
        }
    }
    
    private void startDataCollection() {
        client = new OkHttpClient.Builder()
                .pingInterval(15, TimeUnit.SECONDS)
                .build();

        // Conectar ao stream BRL
        Request requestBRL = new Request.Builder().url(WS_URL_BRL).build();
        WebSocketListener listenerBRL = createWebSocketListener("BRL");
        brlWebSocket = client.newWebSocket(requestBRL, listenerBRL);

        // Conectar ao stream USD
        Request requestUSD = new Request.Builder().url(WS_URL_USD).build();
        WebSocketListener listenerUSD = createWebSocketListener("USD");
        usdWebSocket = client.newWebSocket(requestUSD, listenerUSD);

        // Agendar salvamento a cada 30 segundos
        dataCollectorScheduler = Executors.newScheduledThreadPool(1);
        dataCollectorScheduler.scheduleAtFixedRate(() -> {
            saveDataToJson();
        }, 30, 30, TimeUnit.SECONDS);
    }
    
    private WebSocketListener createWebSocketListener(String currency) {
        return new WebSocketListener() {
            @Override
            public void onOpen(WebSocket ws, Response r) {
                System.out.println("Conectado ao stream da Binance para BTC/" + currency);
            }

            @Override
            public void onMessage(WebSocket ws, String text) {
                try {
                    JsonNode node = MAPPER.readTree(text);
                    String price = node.path("p").asText();
                    
                    if ("BRL".equals(currency)) {
                        lastBtcBrlPrice = price;
                        System.out.println("BTC/BRL (trade): " + price);
                    } else {
                        lastBtcUsdPrice = price;
                        System.out.println("BTC/USD (trade): " + price);
                    }
                } catch (Exception e) {
                    System.err.println("Erro parse: " + e.getMessage());
                }
            }

            @Override
            public void onFailure(WebSocket ws, Throwable t, Response r) {
                System.err.println("WebSocket falhou para " + currency + ": " + t.getMessage());
            }

            @Override
            public void onClosing(WebSocket ws, int code, String reason) {
                System.out.println("Fechando " + currency + ": " + code + " / " + reason);
                ws.close(1000, null);
            }
        };
    }
    
    private void saveDataToJson() {
        try {
            LocalDateTime now = LocalDateTime.now();
            String timestamp = now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            String date = now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            String time = now.format(DateTimeFormatter.ofPattern("HH:mm:ss"));

            // Salvar dados BRL
            saveToJsonFile(BRL_FILE, lastBtcBrlPrice, timestamp, date, time);
            
            // Salvar dados USD
            saveToJsonFile(USD_FILE, lastBtcUsdPrice, timestamp, date, time);

            // Print apenas a cada 5 minutos para reduzir spam
            if (now.getMinute() % 5 == 0 && now.getSecond() < 30) {
                System.out.println("Dados salvos em " + timestamp + " - BRL: " + lastBtcBrlPrice + " | USD: " + lastBtcUsdPrice);
            }
        } catch (Exception e) {
            System.err.println("Erro ao salvar dados: " + e.getMessage());
        }
    }
    
    private void saveToJsonFile(String filename, String price, String timestamp, String date, String time) throws IOException {
        File file = new File(filename);
        ObjectNode root = (ObjectNode) MAPPER.readTree(file);
        ArrayNode dataArray = (ArrayNode) root.get("data");

        ObjectNode newEntry = MAPPER.createObjectNode();
        newEntry.put("price", price);
        newEntry.put("timestamp", timestamp);
        newEntry.put("date", date);
        newEntry.put("time", time);

        dataArray.add(newEntry);

        // Manter apenas os últimos 1000 registros para não sobrecarregar
        if (dataArray.size() > 1000) {
            ArrayNode newArray = MAPPER.createArrayNode();
            for (int i = dataArray.size() - 1000; i < dataArray.size(); i++) {
                newArray.add(dataArray.get(i));
            }
            root.set("data", newArray);
        }

        MAPPER.writerWithDefaultPrettyPrinter()
            .with(com.fasterxml.jackson.core.JsonGenerator.Feature.ESCAPE_NON_ASCII)
            .writeValue(file, root);
    }

    private void setupTooltips() {
        // Este método será chamado após os dados serem carregados
        // Os tooltips serão configurados dinamicamente no loadData()
    }
    
    private void toggleTheme() {
        isDarkTheme = !isDarkTheme;
        applyTheme();
    }
    
    private void applyTheme() {
        if (isDarkTheme) {
            // Tema escuro
            root.setStyle("-fx-background-color: #2b2b2b;");
            titleLabel.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #ffffff;");
            statusLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #ffffff;");
            pricesLabel.setStyle("-fx-font-size: 16px; -fx-text-fill: #4CAF50; -fx-font-weight: bold;");
            variationLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #ffffff; -fx-font-style: italic;");
            
            // Estilo dos gráficos para tema escuro
            String darkChartStyle = "-fx-background-color: #3c3c3c; " +
                                  "-fx-text-fill: white; " +
                                  "-fx-chart-plot-background: #2b2b2b; " +
                                  "-fx-chart-vertical-grid-lines-visible: true; " +
                                  "-fx-chart-horizontal-grid-lines-visible: true; " +
                                  "-fx-chart-vertical-grid-line-color: #555555; " +
                                  "-fx-chart-horizontal-grid-line-color: #555555;";
            
            usdChart.setStyle(darkChartStyle);
            brlChart.setStyle(darkChartStyle);
            
            // Eixos dos gráficos
            String darkAxisStyle = "-fx-tick-label-fill: white; -fx-tick-label-font-size: 12px; -fx-tick-label-font-weight: bold;";
            usdChart.getXAxis().setStyle(darkAxisStyle);
            usdChart.getYAxis().setStyle(darkAxisStyle);
            brlChart.getXAxis().setStyle(darkAxisStyle);
            brlChart.getYAxis().setStyle(darkAxisStyle);
            
            // Títulos dos gráficos com estilo para tema escuro
            usdChart.setTitle("Bitcoin em Dólares (BTC/USD)");
            brlChart.setTitle("Bitcoin em Reais (BTC/BRL)");
            
            // Aplicar estilo aos títulos dos gráficos
            Platform.runLater(() -> {
                if (usdChart.lookup(".chart-title") != null) {
                    usdChart.lookup(".chart-title").setStyle("-fx-text-fill: white; -fx-font-size: 16px; -fx-font-weight: bold;");
                }
                if (brlChart.lookup(".chart-title") != null) {
                    brlChart.lookup(".chart-title").setStyle("-fx-text-fill: white; -fx-font-size: 16px; -fx-font-weight: bold;");
                }
            });
            
            themeToggle.setText("☀️ Claro");
            themeToggle.setStyle("-fx-background-color: #4CAF50; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 8px 16px;");
        } else {
            // Tema claro
            root.setStyle("-fx-background-color: #f5f5f5;");
            titleLabel.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #2E8B57;");
            statusLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #333333;");
            pricesLabel.setStyle("-fx-font-size: 16px; -fx-text-fill: #2E8B57; -fx-font-weight: bold;");
            variationLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #666666; -fx-font-style: italic;");
            
            // Estilo dos gráficos para tema claro
            String lightChartStyle = "-fx-background-color: white; " +
                                   "-fx-text-fill: black; " +
                                   "-fx-chart-plot-background: #f8f8f8; " +
                                   "-fx-chart-vertical-grid-lines-visible: true; " +
                                   "-fx-chart-horizontal-grid-lines-visible: true; " +
                                   "-fx-chart-vertical-grid-line-color: #e0e0e0; " +
                                   "-fx-chart-horizontal-grid-line-color: #e0e0e0;";
            
            usdChart.setStyle(lightChartStyle);
            brlChart.setStyle(lightChartStyle);
            
            // Eixos dos gráficos
            String lightAxisStyle = "-fx-tick-label-fill: black; -fx-tick-label-font-size: 12px; -fx-tick-label-font-weight: bold;";
            usdChart.getXAxis().setStyle(lightAxisStyle);
            usdChart.getYAxis().setStyle(lightAxisStyle);
            brlChart.getXAxis().setStyle(lightAxisStyle);
            brlChart.getYAxis().setStyle(lightAxisStyle);
            
            // Títulos dos gráficos com estilo para tema claro
            usdChart.setTitle("Bitcoin em Dólares (BTC/USD)");
            brlChart.setTitle("Bitcoin em Reais (BTC/BRL)");
            
            // Aplicar estilo aos títulos dos gráficos
            Platform.runLater(() -> {
                if (usdChart.lookup(".chart-title") != null) {
                    usdChart.lookup(".chart-title").setStyle("-fx-text-fill: black; -fx-font-size: 16px; -fx-font-weight: bold;");
                }
                if (brlChart.lookup(".chart-title") != null) {
                    brlChart.lookup(".chart-title").setStyle("-fx-text-fill: black; -fx-font-size: 16px; -fx-font-weight: bold;");
                }
            });
            
            themeToggle.setText("🌙 Escuro");
            themeToggle.setStyle("-fx-background-color: #2196F3; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 8px 16px;");
        }
    }
    
    private void setupDataPointTooltip(XYChart.Data<Number, Number> data, String currency) {
        // Aguardar o nó ser criado
        Platform.runLater(() -> {
            if (data.getNode() != null) {
                Tooltip tooltip = new Tooltip();
                tooltip.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; " +
                                "-fx-background-color: rgba(0,0,0,0.9); " +
                                "-fx-text-fill: white; " +
                                "-fx-border-color: #333; " +
                                "-fx-border-width: 1px; " +
                                "-fx-padding: 8px;");
                
                // Configurar delay para mostrar tooltip
                tooltip.setShowDelay(javafx.util.Duration.millis(100));
                tooltip.setHideDelay(javafx.util.Duration.millis(200));
                
                // Configurar eventos de mouse
                data.getNode().setOnMouseEntered(event -> {
                    int index = data.getXValue().intValue();
                    String timestamp = "";
                    String price = "";
                    String currencySymbol = "";
                    
                    if ("USD".equals(currency) && index < usdTimestamps.size()) {
                        timestamp = usdTimestamps.get(index);
                        price = String.format("$%,.2f", data.getYValue().doubleValue());
                        currencySymbol = "USD";
                    } else if ("BRL".equals(currency) && index < brlTimestamps.size()) {
                        timestamp = brlTimestamps.get(index);
                        price = String.format("R$ %,.2f", data.getYValue().doubleValue());
                        currencySymbol = "BRL";
                    }
                    
                    if (!timestamp.isEmpty()) {
                        tooltip.setText(String.format("₿ Bitcoin (%s)\n" +
                                                    "Horário: %s\n" +
                                                    "Preço: %s", 
                                                    currencySymbol, timestamp, price));
                        tooltip.show(data.getNode(), event.getScreenX() + 15, event.getScreenY() - 30);
                    }
                    
                    // Efeito visual
                    data.getNode().setStyle("-fx-background-color: rgba(255,255,255,0.3); -fx-background-radius: 3px;");
                });
                
                data.getNode().setOnMouseExited(event -> {
                    tooltip.hide();
                    data.getNode().setStyle("");
                });
                
                // Adicionar evento de mouse moved para manter tooltip visível
                data.getNode().setOnMouseMoved(event -> {
                    if (tooltip.isShowing()) {
                        tooltip.show(data.getNode(), event.getScreenX() + 15, event.getScreenY() - 30);
                    }
                });
            }
        });
    }

    
    private void loadData() {
        Platform.runLater(() -> {
            statusLabel.setText("Carregando dados...");
            statusLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #333333;");
        });
        
        Task<Void> task = new Task<Void>() {
            @Override
            protected Void call() throws Exception {
                try {
                    // Ler dados USD
                    File usdFile = new File(USD_FILE);
                    if (usdFile.exists()) {
                        String usdContent = new String(java.nio.file.Files.readAllBytes(usdFile.toPath()), StandardCharsets.UTF_8);
                        JsonNode usdRoot = MAPPER.readTree(usdContent);
                        JsonNode usdDataArray = usdRoot.get("data");
                        
                        Platform.runLater(() -> {
                            usdSeries.getData().clear();
                            usdTimestamps.clear();
                            
                            if (usdDataArray != null && usdDataArray.isArray()) {
                                double minPrice = Double.MAX_VALUE;
                                double maxPrice = Double.MIN_VALUE;
                                int index = 0;
                                
                                for (JsonNode item : usdDataArray) {
                                    double price = item.get("price").asDouble();
                                    String timestamp = item.get("time").asText();
                                    
                                    XYChart.Data<Number, Number> dataPoint = new XYChart.Data<>(index, price);
                                    usdSeries.getData().add(dataPoint);
                                    usdTimestamps.add(timestamp);
                                    
                                    minPrice = Math.min(minPrice, price);
                                    maxPrice = Math.max(maxPrice, price);
                                    index++;
                                }
                                
                                // Configurar tooltips para os novos dados
                                for (XYChart.Data<Number, Number> data : usdSeries.getData()) {
                                    setupDataPointTooltip(data, "USD");
                                }
                                
                                // Ajustar escala dinamicamente com margem de 2%
                                if (maxPrice > minPrice) {
                                    double range = maxPrice - minPrice;
                                    double margin = range * 0.02; // 2% de margem
                                    double lowerBound = minPrice - margin;
                                    double upperBound = maxPrice + margin;
                                    
                                    NumberAxis yAxis = (NumberAxis) usdChart.getYAxis();
                                    yAxis.setLowerBound(lowerBound);
                                    yAxis.setUpperBound(upperBound);
                                    yAxis.setAutoRanging(false);
                                }
                            }
                        });
                    }
                    
                    // Ler dados BRL
                    File brlFile = new File(BRL_FILE);
                    if (brlFile.exists()) {
                        String brlContent = new String(java.nio.file.Files.readAllBytes(brlFile.toPath()), StandardCharsets.UTF_8);
                        JsonNode brlRoot = MAPPER.readTree(brlContent);
                        JsonNode brlDataArray = brlRoot.get("data");
                        
                        Platform.runLater(() -> {
                            brlSeries.getData().clear();
                            brlTimestamps.clear();
                            
                            if (brlDataArray != null && brlDataArray.isArray()) {
                                double minPrice = Double.MAX_VALUE;
                                double maxPrice = Double.MIN_VALUE;
                                int index = 0;
                                
                                for (JsonNode item : brlDataArray) {
                                    double price = item.get("price").asDouble();
                                    String timestamp = item.get("time").asText();
                                    
                                    XYChart.Data<Number, Number> dataPoint = new XYChart.Data<>(index, price);
                                    brlSeries.getData().add(dataPoint);
                                    brlTimestamps.add(timestamp);
                                    
                                    minPrice = Math.min(minPrice, price);
                                    maxPrice = Math.max(maxPrice, price);
                                    index++;
                                }
                                
                                // Configurar tooltips para os novos dados
                                for (XYChart.Data<Number, Number> data : brlSeries.getData()) {
                                    setupDataPointTooltip(data, "BRL");
                                }
                                
                                // Ajustar escala dinamicamente com margem de 2%
                                if (maxPrice > minPrice) {
                                    double range = maxPrice - minPrice;
                                    double margin = range * 0.02; // 2% de margem
                                    double lowerBound = minPrice - margin;
                                    double upperBound = maxPrice + margin;
                                    
                                    NumberAxis yAxis = (NumberAxis) brlChart.getYAxis();
                                    yAxis.setLowerBound(lowerBound);
                                    yAxis.setUpperBound(upperBound);
                                    yAxis.setAutoRanging(false);
                                }
                            }
                        });
                    }
                    
                    // Atualizar labels de status
                    Platform.runLater(() -> updateStatus());
                    
                } catch (IOException e) {
                    Platform.runLater(() -> {
                        statusLabel.setText("Erro ao carregar dados: " + e.getMessage());
                        statusLabel.setStyle("-fx-font-size: 14px; -fx-text-fill: #FF0000; -fx-font-weight: bold;");
                    });
                }
                return null;
            }
        };
        
        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }
    
    private void updateStatus() {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", new Locale("pt", "BR"));
            String currentTime = sdf.format(new Date());
            statusLabel.setText("Última atualização: " + currentTime);
            statusLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #333333;");
            
            // Obter últimos preços
            String usdPrice = getLastPrice(USD_FILE);
            String brlPrice = getLastPrice(BRL_FILE);
            
            if (!usdPrice.equals("N/A") && !brlPrice.equals("N/A")) {
                DecimalFormat brlFormat = new DecimalFormat("#,##0.00", new java.text.DecimalFormatSymbols(new Locale("pt", "BR")));
                DecimalFormat usdFormat = new DecimalFormat("#,##0.00", new java.text.DecimalFormatSymbols(new Locale("en", "US")));
                
                pricesLabel.setText(String.format("BTC/USD: $%s | BTC/BRL: R$ %s", 
                    usdFormat.format(Double.parseDouble(usdPrice)),
                    brlFormat.format(Double.parseDouble(brlPrice))));
                pricesLabel.setStyle("-fx-font-size: 16px; -fx-text-fill: #2E8B57; -fx-font-weight: bold;");
                
                // Calcular variações
                calculateAndDisplayVariations();
            } else {
                pricesLabel.setText("Aguardando dados dos preços...");
                pricesLabel.setStyle("-fx-font-size: 16px; -fx-text-fill: #FF6347; -fx-font-weight: bold;");
                variationLabel.setText("Variação: Aguardando dados...");
                variationLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #666666; -fx-font-style: italic;");
            }
            
        } catch (Exception e) {
            statusLabel.setText("Erro ao atualizar status: " + e.getMessage());
            statusLabel.setStyle("-fx-font-size: 14px; -fx-text-fill: #FF0000; -fx-font-weight: bold;");
        }
    }
    
    private void calculateAndDisplayVariations() {
        try {
            // Calcular variação USD
            double usdVariation = calculateVariation(USD_FILE);
            // Calcular variação BRL
            double brlVariation = calculateVariation(BRL_FILE);
            
            String usdVarText = String.format("%.2f%%", usdVariation);
            String brlVarText = String.format("%.2f%%", brlVariation);
            
            String usdColor = usdVariation >= 0 ? "#2E8B57" : "#DC143C"; // Verde para positivo, vermelho para negativo
            String brlColor = brlVariation >= 0 ? "#2E8B57" : "#DC143C";
            
            variationLabel.setText(String.format("Variação USD: %s | Variação BRL: %s", usdVarText, brlVarText));
            variationLabel.setStyle(String.format("-fx-font-size: 12px; -fx-text-fill: #333333; -fx-font-weight: bold;"));
            
        } catch (Exception e) {
            variationLabel.setText("Erro ao calcular variações");
            variationLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #FF0000; -fx-font-style: italic;");
        }
    }
    
    private double calculateVariation(String filename) {
        try {
            File file = new File(filename);
            if (!file.exists()) return 0.0;
            
            String content = new String(java.nio.file.Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            JsonNode root = MAPPER.readTree(content);
            JsonNode dataArray = root.get("data");
            
            if (dataArray != null && dataArray.isArray() && dataArray.size() >= 2) {
                double firstPrice = dataArray.get(0).get("price").asDouble();
                double lastPrice = dataArray.get(dataArray.size() - 1).get("price").asDouble();
                
                return ((lastPrice - firstPrice) / firstPrice) * 100;
            }
        } catch (Exception e) {
            System.err.println("Erro ao calcular variação: " + e.getMessage());
        }
        return 0.0;
    }
    
    private String getLastPrice(String filename) {
        try {
            File file = new File(filename);
            if (!file.exists()) return "N/A";
            
            String content = new String(java.nio.file.Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            JsonNode root = MAPPER.readTree(content);
            JsonNode dataArray = root.get("data");
            
            if (dataArray != null && dataArray.isArray() && dataArray.size() > 0) {
                JsonNode lastItem = dataArray.get(dataArray.size() - 1);
                return lastItem.get("price").asText();
            }
        } catch (IOException e) {
            System.err.println("Erro ao ler último preço de " + filename + ": " + e.getMessage());
        }
        return "N/A";
    }

    public static void main(String[] args) {
        launch(args);
    }
}
