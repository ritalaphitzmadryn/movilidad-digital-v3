package md.ui.impl.javafx.map;

import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import md.logica.RutaGraphHopperService;
import netscape.javascript.JSObject;
import java.net.URL;
import java.util.function.BiConsumer;
import java.util.Locale;

public class VisualizadorRutasLeaflet {

    private final WebView webView;
    private final WebEngine webEngine;
    private boolean cargado = false;
    private BiConsumer<String, double[]> listenerSeleccion;
    
   // Declarar el puente como atributo de instancia para evitar que el GC lo destruya
    private final PuenteSeleccionMapa puente = new PuenteSeleccionMapa();

    // Constructor que recibe el WebView del FXML (mapWebView)
    public VisualizadorRutasLeaflet(WebView webView) {
        this.webView = webView;
        this.webEngine = webView.getEngine();

        URL mapUrl = getClass().getResource("/ui/map/mapa.html");
        if (mapUrl != null) {
            webEngine.load(mapUrl.toExternalForm());
        } else {
            System.err.println("No se pudo encontrar el archivo /ui/map/mapa.html");
        }

        webEngine.getLoadWorker().stateProperty().addListener((obs, oldValue, newValue) -> {
            if (newValue == Worker.State.SUCCEEDED) {
                cargado = true;
                conectarPuente();
            }
        });
    }

    private void conectarPuente() {
        try {
            JSObject ventana = (JSObject) webEngine.executeScript("window");
            ventana.setMember("javaBridge", this.puente);
            System.out.println("Puente JavaScript (javaBridge) conectado exitosamente desde Java.");
        } catch (Exception e) {
            System.err.println("Error al conectar el puente JavaScript: " + e.getMessage());
        }
    }

    public void configurarSeleccion(BiConsumer<String, double[]> listener) {
        this.listenerSeleccion = listener;
    }

    public void activarSeleccion(String tipo) {
        if (cargado && webEngine != null) {
        	Platform.runLater(new Runnable() {
        		@Override
        		public void run() {
        			try {
        				webEngine.executeScript(String.format(Locale.US, "activarSeleccion('%s');", tipo));
        			} catch (Exception e) {
        				System.err.println("Error al ejecutar activarSeleccion en JS: " + e.getMessage());
        			}
        		}
        	});
        }
    }
    
    public void mostrarMarcador(String tipo, double lat, double lon) {
        if (cargado && webEngine != null && Double.isFinite(lat) && Double.isFinite(lon)) {
        	Platform.runLater(() -> webEngine.executeScript(
        			String.format(Locale.US, "mostrarMarcadorSeleccion('%s', %.6f, %.6f);", tipo, lat, lon)));
        }
    }
    public void trazarRutasCompletas(double latM, double lonM, double latO, double lonO, double latD, double lonD, 
    		String jsonCoordsAcercamiento, String jsonCoordsTraslado) {
        if (!cargado || webEngine == null) {
        	System.out.println("El mapa aún se está cargando.");
        	return;
        }
        String acercamiento = normalizarArrayJson(jsonCoordsAcercamiento);
        String traslado = normalizarArrayJson(jsonCoordsTraslado);

        // Se envían los arreglos reales a JavaScript tal como indica la sección 4.5 del apunte
        System.out.printf(Locale.US, 
        	"TrazandoRutas -> Movil:(%.6f, %.6f) Origen: (%.6f, %.6f) Destino: (%.6f, %.6f) | ptsAcercamiento=%d | ptsTraslado=%d%n)", 
            latM, lonM, latO, lonO, latD, lonD,
            contarParesCoords(acercamiento), contarParesCoords(traslado));
        
        String script = String.format(Locale.US, 
        	"trazarRutasCompletas(%.6f, %.6f, %.6f, %.6f, %.6f, %.6f, %s, %s);",
        	latM, lonM, latO, lonO, latD, lonD, acercamiento, traslado);
        
        Platform.runLater(() -> {
        	try {
        		webEngine.executeScript(script);
        	} catch (Exception e) {
        		System.err.println("Error al ejecutar trazarRutasCompletas en JS" + e.getMessage());
        	}
        });
    }
    //Sobrecarga delegada: reutiliza la misma lógica sin duplicarla
    public void trazarRutasCompletas(double latM, double lonM, double latO, double lonO, double latD, double lonD, 
    	String jsArrayCoordenadasTraslado) {
    	trazarRutasCompletas(latM, lonM, latO, lonO, latD, lonD, "[]", jsArrayCoordenadasTraslado);
    }

    public void limpiarSeleccionYRutas() {
        if (cargado && webEngine != null) {
        	Platform.runLater(() -> {
        		try {
        			webEngine.executeScript("limpiarYReactivarOrigen();");
            } catch (Exception e) {
                System.err.println("Error al limpiar el mapa: " + e.getMessage());
            }
        });
        } else {
            System.out.println("El mapa aún se está cargando.");
        }
    }
    
    public void mostrarRutaGraphHopper(double latOrigen, double lonOrigen, double latDestino, double lonDestino) {
        com.graphhopper.util.PointList puntos = RutaGraphHopperService.obtenerPuntosRuta(
                latOrigen, lonOrigen, latDestino, lonDestino
        );
        if (puntos == null || puntos.isEmpty()) {
        	System.out.println("GraphHopper no devolvió puntos para (" + latOrigen + "," + lonOrigen + ") -> (" + latDestino + "," + lonDestino + ")");
            return;
        }
        
        String latLngsJson = pointListAJson(puntos);

        Platform.runLater(() -> {
            if (cargado && webEngine != null) {
                try {
                    String js =
                        "(function() {" +
                        "  if (typeof map === 'undefined' || !map) return;" +
                        "  if (window.rutaGHLayer) { map.removeLayer(window.rutaGHLayer); }" +
                        "  var coords = " + latLngsJson + ";" +
                        "  window.rutaGHLayer = L.polyline(coords, {color: '#1976d2', weight: 5, opacity: 0.85}).addTo(map);" +
                        "  map.fitBounds(window.rutaGHLayer.getBounds(), {padding: [25, 25]});" +
                        "})();";
                    webEngine.executeScript(js);
                } catch (Exception e) {
                    System.err.println("Error al dibujar ruta de GraphHopper en Leaflet: " + e.getMessage());
                }
            } else {
                System.out.println("El mapa aún se está cargando.");
            }
        });
    }
    public static String pointListAJson(com.graphhopper.util.PointList puntos) {
        if (puntos == null || puntos.isEmpty()) {
            return "[]";
        }
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < puntos.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(String.format(Locale.US, "[%.6f,%.6f]", puntos.getLat(i), puntos.getLon(i)));
        }
        sb.append("]");
        return sb.toString();
    }

    private String normalizarArrayJson(String json) {
        if (json == null) return "[]";
        String limpio = json.trim();
        if (limpio.isEmpty() || "null".equalsIgnoreCase(limpio) || "undefined".equalsIgnoreCase(limpio)) {
            return "[]";
        }
        return limpio;
    }

    private int contarParesCoords(String jsonArray) {
        if (jsonArray == null || jsonArray.length() < 4) return 0;
        int contador = 0;
        for (int i = 0; i < jsonArray.length(); i++) {
            if (jsonArray.charAt(i) == '[') contador++;
        }
        // Restamos el corchete de apertura del array principal "[ [lat,lon], ... ]"
        return Math.max(0, contador - 1);
    }
    public class PuenteSeleccionMapa {
        public void seleccionarPunto(String tipo, double lat, double lon) {
        	System.out.println("🟢 ¡ÉXITO! El puente JavaScript conectó con Java. Tipo: " + tipo + " | Lat: " + lat + " | Lon: " + lon);
            Platform.runLater(() -> {
                if (listenerSeleccion != null) {
                    listenerSeleccion.accept(tipo, new double[]{lat, lon});
                }
            });
        }
    }
}