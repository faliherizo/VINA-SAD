package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Une consultation consignée au dossier de santé d'un usager (critère 5.8, ADR-0076), telle que le suivi du réalisé la
 * lit : quand elle a été réalisée, son motif et son auteur. Une copie, livrée par le port {@link ConsultationsTenues}.
 */
public record ConsultationTenue(UUID consultation, IdentifiantUsager usager, Instant realiseeA, String motif,
                                String auteur) {

    public ConsultationTenue {
        if (consultation == null || usager == null || realiseeA == null || auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.consultation-tenue-nomme-sa-consultation-son",
                    "Une consultation tenue nomme sa consultation, son usager, son moment et son "
                    + "auteur.");
        }
        motif = motif == null ? "" : motif;
    }
}
