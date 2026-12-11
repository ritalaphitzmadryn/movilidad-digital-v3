package md.concurrencia;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;
import md.logica.GestorMovilidad;
import md.modelo.Servicio;
import md.modelo.Ubicacion;
import md.modelo.Usuario;
import md.modelo.Viaje;

public class GeneradorDemandaTask implements Runnable {

    private final TableroViajes tablero;
    private final GestorMovilidad gestor;
    private final List<Usuario> clientes;
    private final List<Servicio> servicios;
    private final ConfiguracionSimulacion config;
    private final Random random;

    public GeneradorDemandaTask(TableroViajes tablero, GestorMovilidad gestor,
                                List<Usuario> clientes, List<Servicio> servicios,
                                ConfiguracionSimulacion config) {
        this.tablero = tablero;
        this.gestor = gestor;
        this.clientes = clientes;
        this.servicios = servicios;
        this.config = config;
        this.random = new Random();
    }

    @Override
    public void run() {
        long duracionMs = config.getDuracionEmisionSegundos() * 1000L;
        long tiempoFin = System.currentTimeMillis() + duracionMs;
        int emitidos = 0;
        List<Ubicacion> puntos = config.getPuntosUrbanos();

        try {
            while (System.currentTimeMillis() < tiempoFin && !Thread.currentThread().isInterrupted()) {
                int minMs = config.getIntervaloMinDemandaMs();
                int maxMs = config.getIntervaloMaxDemandaMs();
                int espera = minMs + random.nextInt(Math.max(1, maxMs - minMs));
                Thread.sleep(espera);

                if (System.currentTimeMillis() >= tiempoFin) {
                    break;
                }

                Usuario cliente = clientes.get(random.nextInt(clientes.size()));
                Servicio servicio = servicios.get(random.nextInt(servicios.size()));

                Ubicacion origen = puntos.get(random.nextInt(puntos.size()));
                Ubicacion destino;
                do {
                    destino = puntos.get(random.nextInt(puntos.size()));
                } while (origen == destino);

                Viaje viaje;
                tablero.adquirirLock();
                try {
                    viaje = gestor.solicitarViaje(cliente, servicio, origen, destino, LocalDateTime.now());
                } finally {
                    tablero.liberarLock();
                }

                tablero.publicarViaje(viaje);
                emitidos++;
            }

            System.out.println("\n[GeneradorDemanda] Tiempo de emisión cumplido (" + emitidos + " solicitudes generadas). Cerrando emisión...\n");
            tablero.marcarFinEmision();

            // Espera breve para que los conductores tomen viajes compatibles pendientes
            long limiteEspera = System.currentTimeMillis() + 2000L;
            while (tablero.getCantidadPendientes() > 0 && System.currentTimeMillis() < limiteEspera) {
                Thread.sleep(config.getTiempoEsperaCierreMs());
            }

            // Cancela viajes sin conductor compatible al cierre de la jornada
            List<Viaje> sinMatch = tablero.drenarPendientesRestantes();
            if (!sinMatch.isEmpty()) {
                tablero.adquirirLock();
                try {
                    for (Viaje v : sinMatch) {
                        gestor.cancelarViaje(v.getId(), LocalDateTime.now(), "Sin conductor compatible disponible", v.getCliente());
                        String idCorto = v.getId().toString().substring(0, 8);
                        System.out.println("   [Sin Match] Solicitud #" + idCorto + " cancelada por falta de vehículo compatible.");
                    }
                } finally {
                    tablero.liberarLock();
                }
            }

            tablero.marcarFinEmision();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            tablero.marcarFinEmision();
            System.out.println("[GeneradorDemanda] Ejecución interrumpida.");
        }
    }
}