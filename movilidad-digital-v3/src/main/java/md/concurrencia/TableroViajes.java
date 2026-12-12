package md.concurrencia;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import md.logica.GestorMovilidad;
import md.modelo.Conductor;
import md.modelo.EstadoConductor;
import md.modelo.Servicio;
import md.modelo.Usuario;
import md.modelo.Vehiculo;
import md.modelo.Viaje;

public class TableroViajes {

    public static class BajaViajeRegistro {
        private final Viaje viaje;
        private final String motivo;
        private final long esperaMs;
        private final int ciclosSinMatch;

        public BajaViajeRegistro(Viaje viaje, String motivo, long esperaMs, int ciclosSinMatch) {
            this.viaje = viaje;
            this.motivo = motivo;
            this.esperaMs = esperaMs;
            this.ciclosSinMatch = ciclosSinMatch;
        }

        public Viaje getViaje() { return viaje; }
        public String getMotivo() { return motivo; }
        public long getEsperaMs() { return esperaMs; }
        public int getCiclosSinMatch() { return ciclosSinMatch; }
    }

    private static class EntradaViaje {
        final Viaje viaje;
        final long timestampSolicitudMs;
        int ciclosSinMatch;

        EntradaViaje(Viaje viaje, long timestampSolicitudMs) {
            this.viaje = viaje;
            this.timestampSolicitudMs = timestampSolicitudMs;
            this.ciclosSinMatch = 0;
        }
    }

    private static class AsignacionPendiente {
        Viaje viaje;
        boolean sinMasTrabajo = false;
    }

    private final int capacidadMaxima;
    private final long maxEsperaViajeMs;
    private final int maxCiclosRechazoViaje;
    private final int intervaloControlMs;
    private final GestorMovilidad gestor;

    private final LinkedList<EntradaViaje> colaViajes = new LinkedList<>();
    private final Map<String, Usuario> conductoresRegistrados = new LinkedHashMap<>();
    private final Map<String, AsignacionPendiente> asignacionesPorConductor = new HashMap<>();
    private final List<BajaViajeRegistro> viajesDadosDeBaja = new ArrayList<>();

    private final ReentrantLock lockTablero = new ReentrantLock(true);
    private final Condition hayEspacio = lockTablero.newCondition();
    private final Condition cambioEstado = lockTablero.newCondition();

    private boolean emisionFinalizada = false;

    public TableroViajes(GestorMovilidad gestor, ConfiguracionSimulacion config) {
        this.gestor = gestor;
        this.capacidadMaxima = Math.max(1, config.getCapacidadTablero());
        this.maxEsperaViajeMs = Math.max(100L, config.getMaxEsperaViajeMs());
        this.maxCiclosRechazoViaje = Math.max(1, config.getMaxCiclosRechazoViaje());
        this.intervaloControlMs = Math.max(50, config.getIntervaloControlTableroMs());
    }

    public void registrarConductorEnTablero(Usuario usuarioConductor) {
        if (usuarioConductor == null || usuarioConductor.getConductor() == null) {
            return;
        }
        lockTablero.lock();
        try {
            String id = usuarioConductor.getId();
            conductoresRegistrados.put(id, usuarioConductor);
            asignacionesPorConductor.putIfAbsent(id, new AsignacionPendiente());
        } finally {
            lockTablero.unlock();
        }
    }

    public void publicarViaje(Viaje viaje) throws InterruptedException {
        if (viaje == null) {
            return;
        }
        lockTablero.lock();
        try {
            while (colaViajes.size() >= capacidadMaxima && !emisionFinalizada) {
                hayEspacio.await();
            }
            if (emisionFinalizada) {
                return;
            }

            colaViajes.addLast(new EntradaViaje(viaje, System.currentTimeMillis()));

            String idCorto = viaje.getId().toString().substring(0, 8);
            String cliente = viaje.getCliente() != null ? viaje.getCliente().getNombre() : "Desconocido";
            String servicio = viaje.getServicio() != null
                    ? viaje.getServicio().getNombre() + " (" + viaje.getServicio().getTipoServicio() + ")"
                    : "N/D";
            String origen = viaje.getOrigen() != null ? viaje.getOrigen().getDireccion() : "Origen";
            String destino = viaje.getDestino() != null ? viaje.getDestino().getDireccion() : "Destino";
            String costo = String.format("%.2f", viaje.getCostoCalculado());

            System.out.println("[Tablero] Nueva solicitud #" + idCorto
                    + " | Cliente: " + cliente
                    + " | Servicio: " + servicio
                    + " | Origen: " + origen
                    + " -> Destino: " + destino
                    + " | Tarifa est.: $" + costo);

            despacharViajesFIFO();
            cambioEstado.signalAll();
        } finally {
            lockTablero.unlock();
        }
    }

    /**
     * Solicita el próximo viaje asignado para este conductor.
     * El despacho es FIFO por orden de llegada del viaje: siempre se evalúa primero el viaje más antiguo
     * contra los conductores disponibles; si ninguno matchea, se incrementa su contador de ciclos/tiempo
     * y se pasa al siguiente viaje sin perder el orden ni bloquear a los demás conductores.
     */
    public Viaje esperarViajeAsignado(Usuario usuarioConductor) throws InterruptedException {
        if (usuarioConductor == null || usuarioConductor.getConductor() == null) {
            return null;
        }
        String idConductor = usuarioConductor.getId();

        lockTablero.lock();
        try {
            AsignacionPendiente buzón = asignacionesPorConductor.computeIfAbsent(idConductor, k -> new AsignacionPendiente());

            while (true) {
                despacharViajesFIFO();

                if (buzón.viaje != null) {
                    Viaje tomado = buzón.viaje;
                    buzón.viaje = null;
                    hayEspacio.signalAll();
                    return tomado;
                }

                if (buzón.sinMasTrabajo) {
                    return null;
                }

                cambioEstado.await(intervaloControlMs, TimeUnit.MILLISECONDS);
            }
        } finally {
            lockTablero.unlock();
        }
    }

    public void notificarConductorDisponible(Usuario usuarioConductor) {
        if (usuarioConductor == null || usuarioConductor.getConductor() == null) {
            return;
        }
        lockTablero.lock();
        try {
            if (usuarioConductor.getConductor().getVehiculoActivo() != null) {
                usuarioConductor.getConductor().setEstadoConductor(EstadoConductor.DISPONIBLE);
            }
            despacharViajesFIFO();
            cambioEstado.signalAll();
        } finally {
            lockTablero.unlock();
        }
    }

    /**
     * Evalúa los viajes en orden FIFO (del más antiguo al más reciente).
     * Verifica vencimiento por tiempo o ciclos completos sin match, y busca un conductor disponible compatible.
     */
    private void despacharViajesFIFO() {
        long ahora = System.currentTimeMillis();

        Iterator<EntradaViaje> it = colaViajes.iterator();
        while (it.hasNext()) {
            EntradaViaje entrada = it.next();
            Viaje viaje = entrada.viaje;
            long esperaActualMs = ahora - entrada.timestampSolicitudMs;

            // 1. Verificar expiración por tiempo máximo de espera
            if (esperaActualMs >= maxEsperaViajeMs) {
                it.remove();
                registrarBaja(entrada, "TIEMPO_EXCEDIDO (" + esperaActualMs + " ms)");
                hayEspacio.signalAll();
                continue;
            }

            // 2. Verificar expiración por cantidad de ciclos completos sin match
            if (entrada.ciclosSinMatch >= maxCiclosRechazoViaje) {
                it.remove();
                registrarBaja(entrada, "CICLOS_SIN_MATCH (" + entrada.ciclosSinMatch + " ciclos)");
                hayEspacio.signalAll();
                continue;
            }

            // 3. Buscar el primer conductor disponible que sea compatible con este viaje
            Usuario conductorAsignado = null;
            for (Usuario candidato : conductoresRegistrados.values()) {
                Conductor perfil = candidato.getConductor();
                AsignacionPendiente buzónCandidato = asignacionesPorConductor.get(candidato.getId());
                if (perfil == null || buzónCandidato == null) {
                    continue;
                }
                boolean libre = perfil.getEstadoConductor() == EstadoConductor.DISPONIBLE && buzónCandidato.viaje == null;
                if (libre && esCompatible(perfil.getVehiculoActivo(), viaje)) {
                    conductorAsignado = candidato;
                    break;
                }
            }

            if (conductorAsignado != null) {
                it.remove();
                conductorAsignado.getConductor().setEstadoConductor(EstadoConductor.VIAJE_A_ORIGEN);
                asignacionesPorConductor.get(conductorAsignado.getId()).viaje = viaje;
                hayEspacio.signalAll();
            } else {
                // Ningún conductor disponible actualmente es compatible con este viaje:
                // permanece en su posición FIFO, suma un ciclo sin match y se evalúa el siguiente viaje.
                entrada.ciclosSinMatch++;
            }
        }

        // Si terminó la emisión y no quedan viajes pendientes, liberar a los conductores sin trabajo
        if (emisionFinalizada && colaViajes.isEmpty()) {
            for (Map.Entry<String, AsignacionPendiente> entry : asignacionesPorConductor.entrySet()) {
                AsignacionPendiente buzón = entry.getValue();
                if (buzón.viaje == null) {
                    buzón.sinMasTrabajo = true;
                }
            }
        }
    }

    private void registrarBaja(EntradaViaje entrada, String motivo) {
        Viaje viaje = entrada.viaje;
        long esperaMs = Math.max(0L, System.currentTimeMillis() - entrada.timestampSolicitudMs);
        String idCorto = viaje.getId().toString().substring(0, 8);

        gestor.cancelarViaje(viaje.getId(), LocalDateTime.now(),
                "Baja por falta de compatibilidad: " + motivo, viaje.getCliente());

        viajesDadosDeBaja.add(new BajaViajeRegistro(viaje, motivo, esperaMs, entrada.ciclosSinMatch));

        System.out.println("   [Baja FIFO] Solicitud #" + idCorto
                + " dada de baja | Motivo: " + motivo
                + " | Espera: " + esperaMs + " ms"
                + " | Ciclos sin match: " + entrada.ciclosSinMatch);
    }

    public void marcarFinEmision() {
        lockTablero.lock();
        try {
            this.emisionFinalizada = true;
            despacharViajesFIFO();
            cambioEstado.signalAll();
            hayEspacio.signalAll();
        } finally {
            lockTablero.unlock();
        }
    }

    public void drenarYCancelarRestantesAlCierre() {
        lockTablero.lock();
        try {
            while (!colaViajes.isEmpty()) {
                EntradaViaje entrada = colaViajes.removeFirst();
                registrarBaja(entrada, "FIN_DE_JORNADA_SIN_MATCH");
            }
            for (AsignacionPendiente buzón : asignacionesPorConductor.values()) {
                if (buzón.viaje == null) {
                    buzón.sinMasTrabajo = true;
                }
            }
            hayEspacio.signalAll();
            cambioEstado.signalAll();
        } finally {
            lockTablero.unlock();
        }
    }

    public int getCantidadPendientes() {
        lockTablero.lock();
        try {
            return colaViajes.size();
        } finally {
            lockTablero.unlock();
        }
    }

    public List<BajaViajeRegistro> getViajesDadosDeBaja() {
        lockTablero.lock();
        try {
            return new ArrayList<>(viajesDadosDeBaja);
        } finally {
            lockTablero.unlock();
        }
    }

    public static boolean esCompatible(Vehiculo vehiculo, Viaje viaje) {
        if (vehiculo == null || viaje == null || viaje.getServicio() == null) {
            return false;
        }
        Servicio serv = viaje.getServicio();
        return vehiculo.getTipoVehiculo() == serv.getTipoVehiculo()
                && vehiculo.getCategoriaVehiculo() == serv.getCategoriaVehiculo()
                && vehiculo.getTiposServicios().contains(serv.getTipoServicio());
    }

    public void adquirirLock() {
        lockTablero.lock();
    }

    public void liberarLock() {
        lockTablero.unlock();
    }
}