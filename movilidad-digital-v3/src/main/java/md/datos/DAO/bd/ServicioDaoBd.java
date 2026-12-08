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
    public List<Viaje> cargarViajesDisponiblesDesdeBd() {
        List<Viaje> lista = new ArrayList<>();
        String sql = "SELECT id, origen_nombre, destino_nombre, estado FROM viaje WHERE estado = 'SOLICITADO'"; 

        try (Connection conn = conexion.conectar();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                // Creamos ubicaciones ficticias o las leemos de la BD según tu estructura
                md.modelo.Ubicacion origen = new md.modelo.Ubicacion(rs.getString("origen_nombre"), 0.0, 0.0);
                md.modelo.Ubicacion destino = new md.modelo.Ubicacion(rs.getString("destino_nombre"), 0.0, 0.0);
                
                // Usamos el constructor válido de Viaje (Cliente, Servicio, Origen, Destino)
                // Nota: Si el cliente o servicio vienen de la BD, deberás consultarlos o pasarlos adecuadamente.
                Viaje viaje = new Viaje(null, null, origen, destino);
                lista.add(viaje);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    private double[] coordenadasPorLugar(String lugar) {
        if (lugar == null) return new double[]{-42.7692, -65.0385};
        String l = lugar.toLowerCase(Locale.ROOT);
        if (l.contains("unpsjb")) return new double[]{-42.7856, -65.0056};
        if (l.contains("costanera")) return new double[]{-42.7685, -65.0320};
        if (l.contains("terminal")) return new double[]{-42.7758, -65.0525};
        if (l.contains("centro")) return new double[]{-42.7692, -65.0385};
        if (l.contains("ecocentro")) return new double[]{-42.7419, -65.0215};
        if (l.contains("puerto madryn")) return new double[]{-42.7660, -65.0250};
        return new double[]{-42.7692, -65.0385};
    }
    
    public List<Viaje> cargarHistorialPorConductor(String emailConductor) {
        List<Viaje> lista = new ArrayList<>();
        String sql = "SELECT nombre, tarifa_base FROM movilidad_digital.servicio ORDER BY nombre DESC";

        try (Connection c = conexion.conectar();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                String nombreRegistro = rs.getString("nombre");
                double costo = rs.getDouble("tarifa_base");

                // Solo incluimos registros con formato de viaje ("origen -> destino...")
                if (nombreRegistro == null || !nombreRegistro.contains(" -> ")) {
                    continue;
                }

                String sinSufijo = nombreRegistro.contains("#")
                        ? nombreRegistro.substring(0, nombreRegistro.lastIndexOf("#"))
                        : nombreRegistro;

                String[] partes = sinSufijo.split(" -> ", 2);
                String origenStr = partes.length > 0 && !partes[0].isBlank() ? partes[0].replaceFirst("^:+\\s*", "").trim() : "Origen";
                String destinoStr = partes.length > 1 && !partes[1].isBlank() ? partes[1].replaceFirst("^:+\\s*", "").trim() : "Destino";

                double[] cO = coordenadasPorLugar(origenStr);
                double[] cD = coordenadasPorLugar(destinoStr);

                md.modelo.Ubicacion origen = new md.modelo.Ubicacion(origenStr, cO[0], cO[1]);
                md.modelo.Ubicacion destino = new md.modelo.Ubicacion(destinoStr, cD[0], cD[1]);

                md.modelo.Servicio srv = new md.modelo.Servicio(
                        nombreRegistro,
                        md.modelo.TipoServicio.PASAJEROS,
                        md.modelo.TipoVehiculo.AUTO,
                        md.modelo.CategoriaVehiculo.ESTANDAR,
                        costo,
                        0.0,
                        0.0
                );

                Usuario cliente = new Usuario();
                Viaje viaje = new Viaje(cliente, srv, origen, destino);
                viaje.finalizar(LocalDateTime.now(), CalificacionViaje.NO_CALIFICADO, CalificacionViaje.NO_CALIFICADO);
                lista.add(viaje);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error al cargar el historial de servicios", e);
        }
        return lista;
    }    
    public void guardarViajeRealizado(md.modelo.Viaje viaje, String emailConductor) {
        
    	String sql = "INSERT INTO movilidad_digital.servicio (nombre, tarifa_base, precio_km, precio_minuto, tipo_vehiculo, categoria_vehiculo, tipo_servicio) VALUES (?, ?, ?, ?, 1, 1, 1)";

        try (Connection c = conexion.conectar();
             PreparedStatement ps = c.prepareStatement(sql)) {
            
            String origenStr = viaje.getOrigen() != null ? viaje.getOrigen().getDireccion() : "Origen";
            String destinoStr = viaje.getDestino() != null ? viaje.getDestino().getDireccion() : "Destino";
            String sufijo = "#" + (System.currentTimeMillis() % 100000);
            String base = origenStr + " -> " + destinoStr;
            int maxBaseLen = 50 - sufijo.length();
            if (maxBaseLen < 0) maxBaseLen = 0;
            if (base.length() > maxBaseLen) {
                base = base.substring(0, Math.max(0, maxBaseLen - 3)) + "...";
            }
            String descripcion = base + sufijo;
          
            ps.setString(1, descripcion);
            ps.setDouble(2, viaje.getCostoCalculado());
            ps.setDouble(3, 0.0);
            ps.setDouble(4, 0.0);
            
            ps.executeUpdate();
            System.out.println("💾 [DAO] ¡Viaje guardado exitosamente en la tabla de servicios!");
            
        } catch (SQLException e) {
            throw new RuntimeException("Error al guardar el viaje realizado en servicios", e);
        }
    }    
}