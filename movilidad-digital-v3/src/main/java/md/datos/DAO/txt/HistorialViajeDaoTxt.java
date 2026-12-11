package md.datos.DAO.txt;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import md.datos.DAO.HistorialViajeDAO;
import md.modelo.EstadoViaje;
import md.modelo.Ubicacion;
import md.modelo.Viaje;

public class HistorialViajeDaoTxt implements HistorialViajeDAO {

    private final Path archivoHistorial;

    public HistorialViajeDaoTxt() {
        this(Paths.get("historial_viajes.txt"));
    }

    public HistorialViajeDaoTxt(String rutaArchivo) {
        this(Paths.get((rutaArchivo != null && !rutaArchivo.isBlank()) ? rutaArchivo.trim() : "historial_viajes.txt"));
    }

    public HistorialViajeDaoTxt(Path archivoHistorial) {
        if (archivoHistorial == null) {
            throw new IllegalArgumentException("La ruta del archivo de historial no puede ser nula");
        }
        this.archivoHistorial = archivoHistorial;
        asegurarArchivo();
    }

    private void asegurarArchivo() {
        try {
            Path parent = archivoHistorial.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }
            if (!Files.exists(archivoHistorial)) {
                Files.createFile(archivoHistorial);
            }
        } catch (IOException e) {
            throw new RuntimeException("No se pudo inicializar el archivo de historial: " + archivoHistorial, e);
        }
    }

    @Override
    public void guardarViajeRealizado(Viaje viaje, String emailConductor) {
        if (viaje == null) {
            throw new IllegalArgumentException("El viaje a guardar no puede ser nulo");
        }

        String id = viaje.getId() != null ? viaje.getId().toString() : UUID.randomUUID().toString();
        String email = emailConductor != null ? escapar(emailConductor) : "";

        String origenDir = (viaje.getOrigen() != null && viaje.getOrigen().getDireccion() != null)
                ? escapar(viaje.getOrigen().getDireccion()) : "";
        String origenLat = viaje.getOrigen() != null ? String.valueOf(viaje.getOrigen().getLatitud()) : "";
        String origenLon = viaje.getOrigen() != null ? String.valueOf(viaje.getOrigen().getLongitud()) : "";

        String destinoDir = (viaje.getDestino() != null && viaje.getDestino().getDireccion() != null)
                ? escapar(viaje.getDestino().getDireccion()) : "";
        String destinoLat = viaje.getDestino() != null ? String.valueOf(viaje.getDestino().getLatitud()) : "";
        String destinoLon = viaje.getDestino() != null ? String.valueOf(viaje.getDestino().getLongitud()) : "";

        double costo = viaje.getCostoCalculado();
        String estado = viaje.getEstadoActual() != null ? viaje.getEstadoActual().name() : EstadoViaje.FINALIZADO.name();
        LocalDateTime fechaFin = viaje.getFechaHoraFin() != null ? viaje.getFechaHoraFin() : LocalDateTime.now();

        String linea = String.join(";",
                id,
                email,
                origenDir,
                origenLat,
                origenLon,
                destinoDir,
                destinoLat,
                destinoLon,
                String.valueOf(costo),
                estado,
                fechaFin.toString()
        );

        try (BufferedWriter bw = Files.newBufferedWriter(
                archivoHistorial,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND)) {
            bw.write(linea);
            bw.newLine();
        } catch (IOException e) {
            throw new RuntimeException("Error al guardar viaje en archivo de historial", e);
        }
    }

    @Override
    public List<Viaje> cargarHistorialPorConductor(String emailConductor) {
        List<Viaje> resultado = new ArrayList<>();
        if (emailConductor == null || emailConductor.isBlank()) {
            return resultado;
        }

        try (BufferedReader br = Files.newBufferedReader(archivoHistorial, StandardCharsets.UTF_8)) {
            String linea;
            while ((linea = br.readLine()) != null) {
                if (linea.isBlank() || linea.trim().startsWith("#")) {
                    continue;
                }
                String[] partes = linea.split(";", -1);
                if (partes.length < 11) {
                    continue;
                }
                String emailLinea = desescapar(partes[1]);
                if (emailConductor.equalsIgnoreCase(emailLinea)) {
                    resultado.add(parsearLinea(partes));
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("Error al leer historial por conductor desde archivo", e);
        }

        resultado.sort(Comparator.comparing(
                Viaje::getFechaHoraFin,
                Comparator.nullsLast(Comparator.reverseOrder())
        ));
        return resultado;
    }

    @Override
    public List<Viaje> cargarTodos() {
        List<Viaje> resultado = new ArrayList<>();

        try (BufferedReader br = Files.newBufferedReader(archivoHistorial, StandardCharsets.UTF_8)) {
            String linea;
            while ((linea = br.readLine()) != null) {
                if (linea.isBlank() || linea.trim().startsWith("#")) {
                    continue;
                }
                String[] partes = linea.split(";", -1);
                if (partes.length >= 11) {
                    resultado.add(parsearLinea(partes));
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("Error al leer todo el historial desde archivo", e);
        }

        resultado.sort(Comparator.comparing(
                Viaje::getFechaHoraFin,
                Comparator.nullsLast(Comparator.reverseOrder())
        ));
        return resultado;
    }

    @Override
    public List<Viaje> buscarPorRangoFechas(LocalDateTime desde, LocalDateTime hasta) {
        List<Viaje> resultado = new ArrayList<>();
        for (Viaje v : cargarTodos()) {
            LocalDateTime fecha = v.getFechaHoraFin();
            if (fecha != null) {
                boolean despuesIgual = (desde == null) || !fecha.isBefore(desde);
                boolean antesIgual = (hasta == null) || !fecha.isAfter(hasta);
                if (despuesIgual && antesIgual) {
                    resultado.add(v);
                }
            }
        }
        return resultado;
    }

    private Viaje parsearLinea(String[] partes) {
        UUID id = parseUuid(partes[0]);

        Ubicacion origen = construirUbicacion(
                desescapar(partes[2]),
                parseDoubleOrNull(partes[3]),
                parseDoubleOrNull(partes[4])
        );

        Ubicacion destino = construirUbicacion(
                desescapar(partes[5]),
                parseDoubleOrNull(partes[6]),
                parseDoubleOrNull(partes[7])
        );

        Double costoObj = parseDoubleOrNull(partes[8]);
        double costo = costoObj != null ? costoObj : 0.0;

        EstadoViaje estado = EstadoViaje.FINALIZADO;
        if (partes[9] != null && !partes[9].isBlank()) {
            try {
                estado = EstadoViaje.valueOf(partes[9].trim());
            } catch (IllegalArgumentException ignored) {
                estado = EstadoViaje.FINALIZADO;
            }
        }

        LocalDateTime fechaFin = null;
        if (partes[10] != null && !partes[10].isBlank()) {
            fechaFin = LocalDateTime.parse(partes[10].trim());
        }

        return new Viaje(
                id,
                null,
                null,
                null,
                origen,
                destino,
                estado,
                null,
                null,
                fechaFin,
                costo
        );
    }

    private Ubicacion construirUbicacion(String direccion, Double lat, Double lon) {
        boolean tieneDir = direccion != null && !direccion.isBlank();
        boolean tieneCoords = lat != null && lon != null;
        if (!tieneDir && !tieneCoords) {
            return null;
        }
        return new Ubicacion(
                tieneDir ? direccion : null,
                lat != null ? lat : 0.0,
                lon != null ? lon : 0.0
        );
    }

    private UUID parseUuid(String raw) {
        if (raw == null || raw.isBlank()) {
            return UUID.randomUUID();
        }
        try {
            return UUID.fromString(raw.trim());
        } catch (IllegalArgumentException e) {
            return UUID.randomUUID();
        }
    }

    private Double parseDoubleOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String escapar(String texto) {
        return texto.replace("\\", "\\\\").replace(";", ",");
    }

    private String desescapar(String texto) {
        return texto.replace("\\\\", "\\");
    }
}