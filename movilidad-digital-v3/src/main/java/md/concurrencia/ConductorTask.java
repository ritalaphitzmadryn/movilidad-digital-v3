package md.concurrencia;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import md.logica.GestorMovilidad;
import md.modelo.CalificacionViaje;
import md.modelo.Conductor;
import md.modelo.EstadoConductor;
import md.modelo.Usuario;
import md.modelo.Vehiculo;
import md.modelo.Viaje;

public class ConductorTask implements Runnable {

    private final Usuario usuarioConductor;
    private final TableroViajes tablero;
    private final GestorMovilidad gestor;
    private final ConfiguracionSimulacion config;
    private final Random random;

    private int viajesRealizados = 0;
    private double recaudacionTotal = 0.0;
    private final List<Viaje> viajesCompletados = new ArrayList<>();

    public ConductorTask(Usuario usuarioConductor, TableroViajes tablero,
                         GestorMovilidad gestor, ConfiguracionSimulacion config) {
        this.usuarioConductor = usuarioConductor;
        this.tablero = tablero;
        this.gestor = gestor;
        this.config = config;
        this.random = new Random();
    }

    @Override
    public void run() {
        Conductor perfilConductor = usuarioConductor.getConductor();
        if (perfilConductor == null) {
            return;
        }

        Vehiculo vehiculo = perfilConductor.getVehiculoActivo();
        if (vehiculo == null) {
            return;
        }

        tablero.registrarConductorEnTablero(usuarioConductor);
        perfilConductor.setEstadoConductor(EstadoConductor.DISPONIBLE);

        String infoVehiculo = vehiculo.getModelo()
                + " [" + vehiculo.getTipoVehiculo() + " - " + vehiculo.getCategoriaVehiculo()
                + " | Patente: " + vehiculo.getPatente() + "]";

        try {
            while (!Thread.currentThread().isInterrupted()) {
                tablero.notificarConductorDisponible(usuarioConductor);
                Viaje viaje = tablero.esperarViajeAsignado(usuarioConductor);

                if (viaje == null) {
                    perfilConductor.setEstadoConductor(EstadoConductor.FUERA_DE_SERVICIO);
                    System.out.println("[Turno Finalizado] Conductor " + usuarioConductor.getNombre() + " se desconecta.");
                    break;
                }

                String idCorto = viaje.getId().toString().substring(0, 8);
                String nombreCliente = viaje.getCliente() != null ? viaje.getCliente().getNombre() : "Cliente";

                tablero.adquirirLock();
                try {
                    gestor.aceptarViaje(viaje.getId(), usuarioConductor, LocalDateTime.now());
                } finally {
                    tablero.liberarLock();
                }

                System.out.println("--> [Aceptado] Conductor: " + usuarioConductor.getNombre()
                        + " | Vehículo: " + infoVehiculo
                        + " | Viaje #" + idCorto + " (Cliente: " + nombreCliente + ")");

                Thread.sleep(config.getTiempoAceptacionBaseMs()
                        + random.nextInt(Math.max(1, config.getTiempoAceptacionAleatorioMs())));

                tablero.adquirirLock();
                try {
                    gestor.iniciarViaje(viaje.getId(), LocalDateTime.now());
                } finally {
                    tablero.liberarLock();
                }

                String destinoDir = viaje.getDestino() != null ? viaje.getDestino().getDireccion() : "Destino";
                System.out.println("    [En curso] Viaje #" + idCorto + " iniciado hacia " + destinoDir);

                Thread.sleep(config.getTiempoTrayectoBaseMs()
                        + random.nextInt(Math.max(1, config.getTiempoTrayectoAleatorioMs())));

                tablero.adquirirLock();
                try {
                    gestor.finalizarViaje(viaje.getId(), LocalDateTime.now(),
                            CalificacionViaje.EXCELENTE, CalificacionViaje.MUY_BUENO);
                } finally {
                    tablero.liberarLock();
                }

                viajesRealizados++;
                recaudacionTotal += viaje.getCostoCalculado();
                viajesCompletados.add(viaje);

                String costoFinal = String.format("%.2f", viaje.getCostoCalculado());
                System.out.println("<-- [Finalizado] Viaje #" + idCorto
                        + " completado por " + usuarioConductor.getNombre()
                        + " | Cliente: " + nombreCliente
                        + " | Importe: $" + costoFinal);
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public int getViajesRealizados() { return viajesRealizados; }
    public double getRecaudacionTotal() { return recaudacionTotal; }
    public Usuario getUsuarioConductor() { return usuarioConductor; }
    public List<Viaje> getViajesCompletados() { return viajesCompletados; }
}