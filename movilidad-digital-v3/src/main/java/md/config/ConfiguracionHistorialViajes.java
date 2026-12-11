package md.config;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import md.modelo.EstadoViaje;
import md.modelo.Ubicacion;
import md.modelo.Viaje;

public class ConfiguracionHistorialViajes {

    public static List<Viaje> cargarHistorial(String archivo) {
        List<Viaje> viajes = new ArrayList<>();
        try (BufferedReader lector = new BufferedReader(new FileReader(archivo))) {
            String linea;
            while ((linea = lector.readLine()) != null) {
                linea = linea.trim();
                if (linea.isEmpty() || linea.startsWith("#")) {
                    continue;
                }
                String[] datos = linea.split(";", -1);
                if (datos.length < 11) {
                    continue;
                }

                UUID id = datos[0].trim().isEmpty() ? UUID.randomUUID() : UUID.fromString(datos[0].trim());
                String origenDir = datos[2].trim();
                Double origenLat = parseDoubleNullable(datos[3]);
                Double origenLon = parseDoubleNullable(datos[4]);
                Ubicacion origen = construirUbicacion(origenDir, origenLat, origenLon);

                String destinoDir = datos[5].trim();
                Double destinoLat = parseDoubleNullable(datos[6]);
                Double destinoLon = parseDoubleNullable(datos[7]);
                Ubicacion destino = construirUbicacion(destinoDir, destinoLat, destinoLon);

                double costo = datos[8].trim().isEmpty() ? 0.0 : Double.parseDouble(datos[8].trim());
                EstadoViaje estado = datos[9].trim().isEmpty()
                        ? EstadoViaje.FINALIZADO
                        : EstadoViaje.valueOf(datos[9].trim().toUpperCase());
                LocalDateTime fechaFin = datos[10].trim().isEmpty()
                        ? null
                        : LocalDateTime.parse(datos[10].trim());

                viajes.add(new Viaje(
                        id, null, null, null,
                        origen, destino, estado,
                        null, null, fechaFin, costo
                ));
            }
        } catch (IOException e) {
            throw new RuntimeException("Error al leer historial de viajes: " + archivo, e);
        }
        return viajes;
    }

    public static void guardarViaje(String archivo, Viaje viaje, String emailConductor) {
        if (viaje == null) {
            throw new IllegalArgumentException("El viaje no puede ser nulo");
        }
        String id = viaje.getId() != null ? viaje.getId().toString() : UUID.randomUUID().toString();
        String email = emailConductor != null ? emailConductor.trim() : "";

        String origenDir = (viaje.getOrigen() != null && viaje.getOrigen().getDireccion() != null)
                ? viaje.getOrigen().getDireccion() : "";
        String origenLat = viaje.getOrigen() != null ? String.valueOf(viaje.getOrigen().getLatitud()) : "";
        String origenLon = viaje.getOrigen() != null ? String.valueOf(viaje.getOrigen().getLongitud()) : "";

        String destinoDir = (viaje.getDestino() != null && viaje.getDestino().getDireccion() != null)
                ? viaje.getDestino().getDireccion() : "";
        String destinoLat = viaje.getDestino() != null ? String.valueOf(viaje.getDestino().getLatitud()) : "";
        String destinoLon = viaje.getDestino() != null ? String.valueOf(viaje.getDestino().getLongitud()) : "";

        double costo = viaje.getCostoCalculado();
        String estado = viaje.getEstadoActual() != null ? viaje.getEstadoActual().name() : EstadoViaje.FINALIZADO.name();
        LocalDateTime fechaFin = viaje.getFechaHoraFin() != null ? viaje.getFechaHoraFin() : LocalDateTime.now();

        String linea = String.join(";",
                id, email,
                origenDir, origenLat, origenLon,
                destinoDir, destinoLat, destinoLon,
                String.valueOf(costo), estado, fechaFin.toString()
        );

        try (BufferedWriter escritor = new BufferedWriter(new FileWriter(archivo, true))) {
            escritor.write(linea);
            escritor.newLine();
        } catch (IOException e) {
            throw new RuntimeException("Error al guardar viaje en historial: " + archivo, e);
        }
    }

    private static Double parseDoubleNullable(String valor) {
        if (valor == null || valor.trim().isEmpty()) {
            return null;
        }
        return Double.parseDouble(valor.trim());
    }

    private static Ubicacion construirUbicacion(String direccion, Double lat, Double lon) {
        boolean tieneDir = direccion != null && !direccion.isEmpty();
        boolean tieneCoords = lat != null && lon != null;
        if (!tieneDir && !tieneCoords) {
            return null;
        }
        return new Ubicacion(tieneDir ? direccion : null, lat != null ? lat : 0.0, lon != null ? lon : 0.0);
    }
}