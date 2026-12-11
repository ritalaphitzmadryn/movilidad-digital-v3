package md.datos.DAO.bd;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import md.datos.DAO.*;
import md.modelo.CalificacionViaje;
import md.modelo.TipoServicio;
import md.modelo.TipoVehiculo;
import md.modelo.Usuario;
import md.modelo.Viaje;
import md.modelo.CategoriaVehiculo;
import md.modelo.Servicio;

/**
 * DAO de servicios sobre una base de datos relacional vía JDBC.
 */
public class ServicioDaoBd implements ServicioDAO{

    private final ConexionBD conexion;

    public ServicioDaoBd(ConexionBD conexion) {
        this.conexion = conexion;
    }
    private TipoServicio mapTipoServicio(int codigo) {
        TipoServicio[] valores = TipoServicio.values();
        if (codigo < 0 || codigo >= valores.length) {
            throw new IllegalArgumentException("Código inválido para TipoServicio: " + codigo);
        }
        return valores[codigo];
    }

    private TipoVehiculo mapTipoVehiculo(int codigo) {
        TipoVehiculo[] valores = TipoVehiculo.values();
        if (codigo < 0 || codigo >= valores.length) {
            throw new IllegalArgumentException("Código inválido para TipoVehiculo: " + codigo);
        }
        return valores[codigo];
    }

    private CategoriaVehiculo mapCategoriaVehiculo(int codigo) {
        CategoriaVehiculo[] valores = CategoriaVehiculo.values();
        if (codigo < 0 || codigo >= valores.length) {
            throw new IllegalArgumentException("Código inválido para CategoriaVehiculo: " + codigo);
        }
        return valores[codigo];
    }
   
    @Override
    public List<Servicio> cargarTodos() {
        List<Servicio> lista = new ArrayList<>();
        String sql = "SELECT nombre, tipo_servicio, tipo_vehiculo, categoria_vehiculo, tarifa_base, precio_km, precio_minuto "
                   + "FROM movilidad_digital.servicio ORDER BY nombre";

        try (Connection c = conexion.conectar();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                lista.add(new Servicio(
                        rs.getString("nombre"),
                        mapTipoServicio(rs.getInt("tipo_servicio")),
                        mapTipoVehiculo(rs.getInt("tipo_vehiculo")),
                        mapCategoriaVehiculo(rs.getInt("categoria_vehiculo")),
                        rs.getDouble("tarifa_base"),
                        rs.getDouble("precio_km"),
                        rs.getDouble("precio_minuto")
                ));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error al cargar los servicios desde la base de datos", e);
        }
        return lista;
    }

    @Override
    public Servicio buscarPorNombre(String nombre) {
        Servicio servicio = null;
        String sql = "SELECT nombre, tipo_servicio, tipo_vehiculo, categoria_vehiculo, tarifa_base, precio_km, precio_minuto "
                   + "FROM movilidad_digital.servicio WHERE nombre = ?";

        try (Connection c = conexion.conectar();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setString(1, nombre);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    servicio = new Servicio(
                            rs.getString("nombre"),
                            mapTipoServicio(rs.getInt("tipo_servicio")),
                            mapTipoVehiculo(rs.getInt("tipo_vehiculo")),
                            mapCategoriaVehiculo(rs.getInt("categoria_vehiculo")),
                            rs.getDouble("tarifa_base"),
                            rs.getDouble("precio_km"),
                            rs.getDouble("precio_minuto")
                    );
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error al buscar el servicio por nombre: " + nombre, e);
        }
        return servicio;
    }

    @Override
    public void guardar(Servicio servicio) {
        String sql = "INSERT INTO movilidad_digital.servicio "
                   + "(nombre, tipo_servicio, tipo_vehiculo, categoria_vehiculo, tarifa_base, precio_km, precio_minuto) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection c = conexion.conectar();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setString(1, servicio.getNombre());
            ps.setInt(2, servicio.getTipoServicio().ordinal());
            ps.setInt(3, servicio.getTipoVehiculo().ordinal());
            ps.setInt(4, servicio.getCategoriaVehiculo().ordinal());
            ps.setDouble(5, servicio.getTarifaBase());
            ps.setDouble(6, servicio.getValorPorKm());
            ps.setDouble(7, servicio.getValorPorMinuto());

            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error al guardar el servicio: " + servicio.getNombre(), e);
        }
    }
    @Override
    public void guardarTodos(List<Servicio> servicios) {
        for (Servicio servicio : servicios) {
        	guardar(servicio);
        }
    }
  
}