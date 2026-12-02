package ca.vinaitsolution.telesoin.domain.travaux;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

/** Fabriques des essais des travaux planifiés : instants à l'heure de Montréal, annonces et fenêtres types. */
final class TravauxDEssai {

    static final ZoneId MONTREAL = ZoneId.of("America/Toronto");
    static final FenetreDeTravaux.Signature ANNONCE =
            new FenetreDeTravaux.Signature("exploitation.a", Instant.parse("2026-12-01T15:00:00Z"));

    private TravauxDEssai() {
    }

    static Instant a(String local) {
        return LocalDateTime.parse(local).atZone(MONTREAL).toInstant();
    }

    static PlageDeTravaux plage(String debut, String fin) {
        return new PlageDeTravaux(a(debut), a(fin));
    }

    static AnnonceDeTravaux annonce(EnvironnementDesTravaux environnement, PlageDeTravaux plage, boolean urgente,
                                    boolean exclue) {
        return new AnnonceDeTravaux(environnement, plage, PorteeDesTravaux.deTouteLaPlateforme(),
                new AnnonceDeTravaux.Motif("Mise à niveau de PostgreSQL", null),
                new AnnonceDeTravaux.Regime(urgente, exclue));
    }

    static FenetreDeTravaux fenetre(EnvironnementDesTravaux environnement, PlageDeTravaux plage, boolean exclue) {
        return FenetreDeTravaux.annoncer(UUID.randomUUID(), annonce(environnement, plage, false, exclue), ANNONCE);
    }

    static String cle(Throwable refus) {
        return ((RegleMetierViolee) refus).motif().orElseThrow().cle();
    }
}
