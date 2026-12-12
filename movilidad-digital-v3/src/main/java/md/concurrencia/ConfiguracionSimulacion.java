package md.concurrencia;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import md.modelo.Ubicacion;

public class ConfiguracionSimulacion {

    private static final String RUTA_RECURSO = "/concurrencia.properties";

    private final int duracionEmisionSegundos;
    private final int intervaloMinDemandaMs;
    private final int intervaloMaxDemandaMs;
    private final int capacidadTablero;
    private final long maxEsperaViajeMs;
    private final int maxCiclosRechazoViaje;
    private final int intervaloControlTableroMs;
    private final int timeoutCierreSegundos;
    private final int tiempoAceptacionBaseMs;
    private final int tiempoAceptacionAleatorioMs;
    private final int tiempoTrayectoBaseMs;
    private final int tiempoTrayectoAleatorioMs;
    private final int tiempoEsperaCierreMs;
    private final List<Ubicacion> puntosUrbanos;

    public ConfiguracionSimulacion() {
        Properties props = cargarPropiedades();

        this.duracionEmisionSegundos = leerInt(props, "duracion.emision.segundos", 12);
        this.intervaloMinDemandaMs = leerInt(props, "intervalo.min.demanda.ms", 600);
        this.intervaloMaxDemandaMs = leerInt(props, "intervalo.max.demanda.ms", 1300);
        this.capacidadTablero = leerInt(props, "capacidad.tablero", 50);
        this.maxEsperaViajeMs = leerLong(props, "max.espera.viaje.ms", 4500L);
        this.maxCiclosRechazoViaje = leerInt(props, "max.ciclos.rechazo.viaje", 3);
        this.intervaloControlTableroMs = leerInt(props, "intervalo.control.tablero.ms", 250);
        this.timeoutCierreSegundos = leerInt(props, "timeout.cierre.segundos", 30);
        this.tiempoAceptacionBaseMs = leerInt(props, "tiempo.aceptacion.base.ms", 700);
        this.tiempoAceptacionAleatorioMs = leerInt(props, "tiempo.aceptacion.aleatorio.ms", 500);
        this.tiempoTrayectoBaseMs = leerInt(props, "tiempo.trayecto.base.ms", 900);
        this.tiempoTrayectoAleatorioMs = leerInt(props, "tiempo.trayecto.aleatorio.ms", 700);
        this.tiempoEsperaCierreMs = leerInt(props, "tiempo.espera.cierre.ms", 300);
        this.puntosUrbanos = parsearPuntosUrbanos(props.getProperty("puntos.urbanos"));
    }

    private Properties cargarPropiedades() {
        Properties props = new Properties();
        try (InputStream is = ConfiguracionSimulacion.class.getResourceAsStream(RUTA_RECURSO)) {
            if (is != null) {
                props.load(is);
            }
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo cargar la configuración de simulación: " + RUTA_RECURSO, e);
        }
        return props;
    }

    private int leerInt(Properties props, String clave, int valorPorDefecto) {
        String raw = props.getProperty(clave);
        if (raw == null || raw.isBlank()) {
            return valorPorDefecto;
        }
        return Integer.parseInt(raw.trim());
    }

    private long leerLong(Properties props, String clave, long valorPorDefecto) {
        String raw = props.getProperty(clave);
        if (raw == null || raw.isBlank()) {
            return valorPorDefecto;
        }
        return Long.parseLong(raw.trim());
    }

    private List<Ubicacion> parsearPuntosUrbanos(String raw) {
        List<Ubicacion> lista = new ArrayList<>();
        if (raw != null && !raw.isBlank()) {
            for (String item : raw.split(";")) {
                String[] partes = item.split("\\|");
                if (partes.length == 3) {
                    double lat = Double.parseDouble(partes[0].trim());
                    double lon = Double.parseDouble(partes[1].trim());
                    String dir = partes[2].trim();
                    lista.add(new Ubicacion(lat, lon, dir));
                }
            }
        }
        if (lista.size() < 2) {
            lista.add(new Ubicacion(-42.7692, -65.0385, "Terminal de Ómnibus"));
            lista.add(new Ubicacion(-42.7745, -65.0412, "Plaza San Martín"));
        }
        return lista;
    }

    public int getDuracionEmisionSegundos() { return duracionEmisionSegundos; }
    public int getIntervaloMinDemandaMs() { return intervaloMinDemandaMs; }
    public int getIntervaloMaxDemandaMs() { return intervaloMaxDemandaMs; }
    public int getCapacidadTablero() { return capacidadTablero; }
    public long getMaxEsperaViajeMs() { return maxEsperaViajeMs; }
    public int getMaxCiclosRechazoViaje() { return maxCiclosRechazoViaje; }
    public int getIntervaloControlTableroMs() { return intervaloControlTableroMs; }
    public int getTimeoutCierreSegundos() { return timeoutCierreSegundos; }
    public int getTiempoAceptacionBaseMs() { return tiempoAceptacionBaseMs; }
    public int getTiempoAceptacionAleatorioMs() { return tiempoAceptacionAleatorioMs; }
    public int getTiempoTrayectoBaseMs() { return tiempoTrayectoBaseMs; }
    public int getTiempoTrayectoAleatorioMs() { return tiempoTrayectoAleatorioMs; }
    public int getTiempoEsperaCierreMs() { return tiempoEsperaCierreMs; }
    public List<Ubicacion> getPuntosUrbanos() { return puntosUrbanos; }
}