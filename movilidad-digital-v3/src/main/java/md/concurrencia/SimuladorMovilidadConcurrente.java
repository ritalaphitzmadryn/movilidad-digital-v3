package md.concurrencia;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import md.config.DAOLoader;
import md.datos.DAO.DAOFactory;
import md.datos.DAO.ServicioDAO;
import md.datos.DAO.UsuariosDAO;
import md.datos.DAO.VehiculosDAO;
import md.logica.GestorMovilidad;
import md.modelo.Conductor;
import md.modelo.EstadoViaje;
import md.modelo.Servicio;
import md.modelo.Usuario;
import md.modelo.Vehiculo;
import md.modelo.Viaje;

public class SimuladorMovilidadConcurrente {

    public static void main(String[] args) {
        System.out.println("=========================================================================");
        System.out.println("                 SIMULACIÓN CONCURRENTE DE SERVICIOS                     ");
        System.out.println("=========================================================================");

        ConfiguracionSimulacion config = new ConfiguracionSimulacion();
        List<ConductorTask> tareasConductores = new ArrayList<>();
        GestorMovilidad gestor = null;
        TableroViajes tablero = null;

        try {
            DAOFactory factory = DAOLoader.getFactory();
            VehiculosDAO vehiculoDAO = factory.getVehiculoDAO();
            UsuariosDAO usuarioDAO = factory.getUsuarioDAO();
            ServicioDAO servicioDAO = factory.getServicioDAO();

            Map<String, Vehiculo> vehiculos = vehiculoDAO.cargarTodos();
            Map<String, Usuario> usuarios = usuarioDAO.cargarTodos();
            List<Servicio> servicios = servicioDAO.cargarTodos();

            gestor = new GestorMovilidad();

            for (Vehiculo v : vehiculos.values()) {
                gestor.registrarVehiculo(v);
            }

            for (Servicio s : servicios) {
                gestor.agregarServicio(s);
            }

            List<Usuario> clientes = new ArrayList<>();
            List<Usuario> conductores = new ArrayList<>();

            for (Usuario u : usuarios.values()) {
                gestor.registrarCliente(u);
                clientes.add(u);

                if (u.getConductor() != null && u.getConductor().getVehiculoActivo() != null) {
                    gestor.registrarConductor(u);
                    conductores.add(u);
                }
            }

            if (conductores.isEmpty() || clientes.isEmpty() || servicios.isEmpty()) {
                System.out.println("Error: Datos insuficientes en almacenamiento para iniciar la simulación.");
                return;
            }

            System.out.println("Recursos inicializados -> Clientes: " + clientes.size()
                    + " | Conductores: " + conductores.size()
                    + " | Servicios: " + servicios.size()
                    + " | Duración: " + config.getDuracionEmisionSegundos() + "s");
            System.out.println("-------------------------------------------------------------------------");

            tablero = new TableroViajes(gestor, config);
            for (Usuario conductor : conductores) {
                tablero.registrarConductorEnTablero(conductor);
            }

            ExecutorService executor = Executors.newFixedThreadPool(conductores.size() + 1);

            GeneradorDemandaTask generadorTask = new GeneradorDemandaTask(
                    tablero, gestor, clientes, servicios, config
            );
            executor.submit(generadorTask);

            for (Usuario conductor : conductores) {
                ConductorTask task = new ConductorTask(conductor, tablero, gestor, config);
                tareasConductores.add(task);
                executor.submit(task);
            }

            executor.shutdown();
            if (!executor.awaitTermination(config.getTimeoutCierreSegundos(), TimeUnit.SECONDS)) {
                System.out.println("[Sistema] Tiempo máximo excedido, forzando cierre de hilos restantes...");
                executor.shutdownNow();
            }

        } catch (Exception e) {
            System.err.println("Error durante la ejecución de la simulación: " + e.getMessage());
            e.printStackTrace();
        }

        System.out.println("=========================================================================");
        System.out.println("                        SIMULACIÓN FINALIZADA                            ");
        System.out.println("=========================================================================");

        printReporteFinal(gestor, tablero, tareasConductores);
    }

    private static void printReporteFinal(GestorMovilidad gestor, TableroViajes tablero, List<ConductorTask> tareasConductores) {
        if (gestor == null) return;

        System.out.println("\n=================================================================================================================================================");
        System.out.println("                                         REPORTE ESTADÍSTICO Y DETALLE FINAL                                                     ");
        System.out.println("=================================================================================================================================================");

        System.out.println("--- 1. DETALLE DE VIAJES REALIZADOS EN LA JORNADA ---");
        System.out.println(String.format("%-10s | %-18s | %-18s | %-28s | %-22s | %-38s | %-10s",
                "ID Viaje", "Cliente", "Conductor", "Vehículo", "Servicio", "Origen -> Destino", "Costo"));
        System.out.println("-------------------------------------------------------------------------------------------------------------------------------------------------");

        int totalViajesGeneral = 0;
        double recaudacionGeneral = 0.0;

        for (ConductorTask ct : tareasConductores) {
            Usuario uConductor = ct.getUsuarioConductor();
            Conductor perfilConductor = uConductor.getConductor();
            if (perfilConductor == null) continue;

            Vehiculo v = perfilConductor.getVehiculoActivo();
            String vehiculoStr = (v != null) ? v.getModelo() + " (" + v.getPatente() + ")" : "Sin vehíc.";

            for (Viaje viaje : perfilConductor.getViajes()) {
                if (viaje.getEstadoActual() != EstadoViaje.FINALIZADO) {
                    continue;
                }

                String idCorto = viaje.getId().toString().substring(0, 8);
                String clienteNombre = viaje.getCliente() != null ? viaje.getCliente().getNombre() : "N/D";
                String servicioNombre = viaje.getServicio() != null
                        ? viaje.getServicio().getNombre() + " (" + viaje.getServicio().getTipoServicio() + ")"
                        : "N/D";
                String ruta = (viaje.getOrigen() != null ? viaje.getOrigen().getDireccion() : "Origen")
                        + " -> " + (viaje.getDestino() != null ? viaje.getDestino().getDireccion() : "Destino");
                String costoStr = "$" + String.format("%.2f", viaje.getCostoCalculado());

                System.out.println(String.format("%-10s | %-18s | %-18s | %-28s | %-22s | %-38s | %-10s",
                        "#" + idCorto,
                        truncar(clienteNombre, 18),
                        truncar(uConductor.getNombre(), 18),
                        truncar(vehiculoStr, 28),
                        truncar(servicioNombre, 22),
                        truncar(ruta, 38),
                        costoStr
                ));

                totalViajesGeneral++;
                recaudacionGeneral += viaje.getCostoCalculado();
            }
        }

        if (totalViajesGeneral == 0) {
            System.out.println("No se completaron viajes durante la ejecución.");
        }

        System.out.println("-------------------------------------------------------------------------------------------------------------------------------------------------");

        System.out.println("\n--- 2. RESUMEN ESTADÍSTICO POR CONDUCTOR ---");
        System.out.println(String.format("%-22s | %-45s | %-25s | %-16s | %-15s",
                "Conductor", "Vehículo Activo", "Tipos de Servicio", "Viajes Realizados", "Recaudación Total"));
        System.out.println("-------------------------------------------------------------------------------------------------------------------------------------------------");

        for (ConductorTask ct : tareasConductores) {
            Usuario u = ct.getUsuarioConductor();
            Vehiculo v = u.getConductor().getVehiculoActivo();

            String vehiculoStr = "Sin vehículo asignado";
            String tiposServiciosStr = "N/D";

            if (v != null) {
                vehiculoStr = String.format("%s (%s) [%s - %s]",
                        v.getModelo(), v.getPatente(), v.getTipoVehiculo(), v.getCategoriaVehiculo());
                tiposServiciosStr = v.getTiposServicios().toString();
            }

            System.out.println(String.format("%-22s | %-45s | %-25s | %-16d | $%14.2f",
                    truncar(u.getNombre(), 22),
                    truncar(vehiculoStr, 45),
                    truncar(tiposServiciosStr, 25),
                    ct.getViajesRealizados(),
                    ct.getRecaudacionTotal()
            ));
        }

        System.out.println("-------------------------------------------------------------------------------------------------------------------------------------------------");

        List<TableroViajes.BajaViajeRegistro> bajas = (tablero != null) ? tablero.getViajesDadosDeBaja() : List.of();
        System.out.println("\n--- 3. VIAJES DADOS DE BAJA POR TIEMPO / CICLOS SIN MATCH ---");
        if (bajas.isEmpty()) {
            System.out.println("No hubo viajes dados de baja por falta de compatibilidad.");
        } else {
            for (TableroViajes.BajaViajeRegistro baja : bajas) {
                Viaje v = baja.getViaje();
                String idCorto = v != null && v.getId() != null ? v.getId().toString().substring(0, 8) : "N/D";
                String serv = (v != null && v.getServicio() != null)
                        ? v.getServicio().getNombre() + " [" + v.getServicio().getTipoVehiculo() + " - " + v.getServicio().getCategoriaVehiculo() + "]"
                        : "N/D";
                System.out.println(String.format("Solicitud #%-8s | Servicio: %-36s | Motivo: %-28s | Espera: %5d ms | Ciclos: %d",
                        idCorto, truncar(serv, 36), truncar(baja.getMotivo(), 28), baja.getEsperaMs(), baja.getCiclosSinMatch()));
            }
        }

        System.out.println("-------------------------------------------------------------------------------------------------------------------------------------------------");
        System.out.println(String.format("TOTALES GENERALES -> Viajes Finalizados: %d | Dados de Baja: %d | Recaudación Flota: $%.2f",
                totalViajesGeneral, bajas.size(), recaudacionGeneral));
        System.out.println("=================================================================================================================================================");
    }

    private static String truncar(String texto, int max) {
        if (texto == null) return "";
        if (texto.length() <= max) return texto;
        return texto.substring(0, Math.max(0, max - 3)) + "...";
    }
}