package md.datos.DAO.bd;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import md.datos.DAO.HistorialViajeDAO;
import md.modelo.Viaje;
import md.modelo.EstadoViaje;
import md.modelo.Ubicacion;

public class HistorialViajeDaoBd implements HistorialViajeDAO {

    private final ConexionBD conexion;

    public HistorialViajeDaoBd(ConexionBD conexion) {
        if (conexion == null) {
            throw new IllegalArgumentException("La conexión a BD no puede ser nula");
        }
        this.conexion = conexion;
    }

    @Override
    public void guardarViajeRealizado(Viaje viaje, String emailConductor) {
        if (viaje == null) {
            throw new IllegalArgumentException("El viaje a guardar no puede ser nulo");
        }

        String origenDir = viaje.getOrigen() != null ? viaje.getOrigen().toString() : null;
        String destinoDir = viaje.getDestino() != null ? viaje.getDestino().toString() : null;

        Double origenLat = viaje.getOrigen() != null ? viaje.getOrigen().getLatitud() : null;
        Double origenLon = viaje.getOrigen() != null ? viaje.getOrigen().getLongitud() : null;
        Double destinoLat = viaje.getDestino() != null ? viaje.getDestino().getLatitud() : null;
        Double destinoLon = viaje.getDestino() != null ? viaje.getDestino().getLongitud() : null;

        double costo = viaje.getCostoCalculado();
        String estado = viaje.getEstadoActual() != null ? viaje.getEstadoActual().name() : null;
        String servicioNombre = viaje.getServicio() != null ? viaje.getServicio().getNombre() : null;
        LocalDateTime fechaFin = viaje.getFechaHoraFin() != null ? viaje.getFechaHoraFin() : LocalDateTime.now();

        String sql = "INSERT INTO movilidad_digital.historial_viajes ("
                + "origen_direccion, origen_lat, origen_lon, "
                + "destino_direccion, destino_lat, destino_lon, "
                + "costo_calculado, estado, email_conductor, "
                + "servicio_nombre, fecha_finalizacion"
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = conexion.conectar();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, origenDir);
            setNullableDouble(ps, 2, origenLat);
            setNullableDouble(ps, 3, origenLon);
            ps.setString(4, destinoDir);
            setNullableDouble(ps, 5, destinoLat);
            setNullableDouble(ps, 6, destinoLon);
            ps.setDouble(7, costo);
            ps.setString(8, estado);
            ps.setString(9, emailConductor);
            ps.setString(10, servicioNombre);
            ps.setTimestamp(11, Timestamp.valueOf(fechaFin));

            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error al guardar viaje realizado en historial_viajes", e);
        }
    }

    @Override
    public List<Viaje> cargarHistorialPorConductor(String emailConductor) {
        String sql = "SELECT * "
                + "FROM movilidad_digital.historial_viajes "
                + "WHERE email_conductor = ? "
                + "ORDER BY fecha_finalizacion DESC";

        List<Viaje> resultado = new ArrayList<>();
        try (Connection conn = conexion.conectar();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, emailConductor);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Viaje v = mapearViajeDesdeResultSet(rs);
                    if (v != null) {
                        resultado.add(v);
                    }
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error al cargar historial por conductor", e);
        }
        return resultado;
    }

    @Override
    public List<Viaje> cargarTodos() {
        String sql = "SELECT * "
                + "FROM movilidad_digital.historial_viajes "
                + "ORDER BY fecha_finalizacion DESC";

        List<Viaje> resultado = new ArrayList<>();
        try (Connection conn = conexion.conectar();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Viaje v = mapearViajeDesdeResultSet(rs);
                if (v != null) {
                    resultado.add(v);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error al cargar todo el historial de viajes", e);
        }
        return resultado;
    }

    @Override
    public List<Viaje> buscarPorRangoFechas(LocalDateTime desde, LocalDateTime hasta) {
        String sql = "SELECT * "
                + "FROM movilidad_digital.historial_viajes "
                + "WHERE fecha_finalizacion BETWEEN ? AND ? "
                + "ORDER BY fecha_finalizacion DESC";

        List<Viaje> resultado = new ArrayList<>();
        try (Connection conn = conexion.conectar();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setTimestamp(1, Timestamp.valueOf(desde));
            ps.setTimestamp(2, Timestamp.valueOf(hasta));

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Viaje v = mapearViajeDesdeResultSet(rs);
                    if (v != null) {
                        resultado.add(v);
                    }
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error al buscar historial por rango de fechas", e);
        }
        return resultado;
    }

    private void setNullableDouble(PreparedStatement ps, int index, Double valor) throws SQLException {
        if (valor == null) {
            ps.setNull(index, Types.DOUBLE);
        } else {
            ps.setDouble(index, valor);
        }
    }

    private Viaje mapearViajeDesdeResultSet(ResultSet rs) throws SQLException {
        String origenDir = rs.getString("origen_direccion");
        double origenLat = rs.getDouble("origen_lat");
        boolean origenLatNull = rs.wasNull();
        double origenLon = rs.getDouble("origen_lon");
        boolean origenLonNull = rs.wasNull();

        Ubicacion origen = null;
        if (origenDir != null || (!origenLatNull && !origenLonNull)) {
            origen = new Ubicacion(
                    origenDir,
                    origenLatNull ? 0.0 : origenLat,
                    origenLonNull ? 0.0 : origenLon
            );
        }

        String destinoDir = rs.getString("destino_direccion");
        double destinoLat = rs.getDouble("destino_lat");
        boolean destinoLatNull = rs.wasNull();
        double destinoLon = rs.getDouble("destino_lon");
        boolean destinoLonNull = rs.wasNull();

        Ubicacion destino = null;
        if (destinoDir != null || (!destinoLatNull && !destinoLonNull)) {
            destino = new Ubicacion(
                    destinoDir,
                    destinoLatNull ? 0.0 : destinoLat,
                    destinoLonNull ? 0.0 : destinoLon
            );
        }

        double costo = rs.getDouble("costo_calculado");
        Timestamp ts = rs.getTimestamp("fecha_finalizacion");
        LocalDateTime fechaFin = ts != null ? ts.toLocalDateTime() : null;

        EstadoViaje estado = EstadoViaje.FINALIZADO;
        String estadoStr = rs.getString("estado");
        if (estadoStr != null && !estadoStr.isBlank()) {
            try {
                estado = EstadoViaje.valueOf(estadoStr.trim());
            } catch (IllegalArgumentException ignored) {
                estado = EstadoViaje.FINALIZADO;
            }
        }

        return new Viaje(
                null,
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
}