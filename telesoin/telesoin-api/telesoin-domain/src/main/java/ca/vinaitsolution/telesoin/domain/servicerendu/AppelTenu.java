package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Un appel audio ou vidéo tenu avec un usager (critère 5.8, ADR-0074), tel que le suivi du réalisé le lit : quand il
 * s'est ouvert, et, s'il a abouti, quand la conversation a commencé et fini. Une copie, livrée par le port
 * {@link AppelsTenus} — les services rendus ne lisent pas les appels eux-mêmes.
 */
public record AppelTenu(UUID appel, IdentifiantUsager usager, Instant ouvertA, Optional<Instant> demarreA,
                        Optional<Instant> termineA, boolean avecVideo) {

    public AppelTenu {
        if (appel == null || usager == null || ouvertA == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.appel-tenu-nomme-son-appel-son-usager-son",
                    "Un appel tenu nomme son appel, son usager et son ouverture.");
        }
        demarreA = demarreA == null ? Optional.empty() : demarreA;
        termineA = termineA == null ? Optional.empty() : termineA;
    }

    /** La conversation, si l'appel a abouti et s'est terminé. */
    public Optional<Intervalle> conversation() {
        return demarreA.flatMap(debut -> termineA.filter(fin -> fin.isAfter(debut))
                .map(fin -> new Intervalle(debut, fin)));
    }
}
