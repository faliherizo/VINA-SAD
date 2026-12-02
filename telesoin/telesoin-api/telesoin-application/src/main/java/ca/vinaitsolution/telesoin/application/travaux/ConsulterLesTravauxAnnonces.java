package ca.vinaitsolution.telesoin.application.travaux;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.travaux.DepotFenetresDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.EnvironnementDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.FenetreDeTravaux;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Devis 14.8 (ADR-0187) — le bandeau de l'application : toute personne connectée voit les travaux annoncés qui
 * toucheront l'environnement où elle travaille et son établissement, dans les trente jours, et ceux en cours.
 *
 * <p>Aucune habilitation particulière : une indisponibilité annoncée concerne autant l'usager à domicile que
 * l'intervenant. L'exploitation, qui n'appartient à aucun établissement, voit toutes les fenêtres de l'environnement.
 */
public class ConsulterLesTravauxAnnonces {

    /** Au-delà, l'annonce reste dans l'avis aux contacts; le bandeau ne la montre qu'à l'approche des travaux. */
    public static final Duration HORIZON = Duration.ofDays(30);

    private final DepotFenetresDeTravaux depot;
    private final EnvironnementDesTravaux environnementServi;
    private final Clock horloge;

    public ConsulterLesTravauxAnnonces(DepotFenetresDeTravaux depot, EnvironnementDesTravaux environnementServi,
                                       Clock horloge) {
        this.depot = depot;
        this.environnementServi = environnementServi;
        this.horloge = horloge;
    }

    /** @param motifEnAnglais {@code null} s'il n'est pas rédigé */
    public record TravauxAnnonces(UUID identifiant, EnvironnementDesTravaux environnement, Instant debut, Instant fin,
                                  String motif, String motifEnAnglais, boolean enCours) {
    }

    public List<TravauxAnnonces> consulter(ContexteAutorisation contexte) {
        Instant maintenant = horloge.instant();
        boolean exploitation = contexte.possede(Role.ROLE_TS_SUPER_ADMIN);
        return depot.toutes().stream()
                .filter(fenetre -> fenetre.estAnnonceeA(maintenant))
                .filter(fenetre -> fenetre.annonce().environnement() == environnementServi)
                .filter(fenetre -> fenetre.annonce().plage().debut().isBefore(maintenant.plus(HORIZON)))
                .filter(fenetre -> exploitation || fenetre.annonce().portee().touche(contexte.etablissement()))
                .sorted(Comparator.comparing(fenetre -> fenetre.annonce().plage().debut()))
                .map(fenetre -> versVue(fenetre, maintenant))
                .toList();
    }

    private static TravauxAnnonces versVue(FenetreDeTravaux fenetre, Instant maintenant) {
        return new TravauxAnnonces(fenetre.identifiant(), fenetre.annonce().environnement(),
                fenetre.annonce().plage().debut(), fenetre.annonce().plage().fin(),
                fenetre.annonce().motif().enFrancais(), fenetre.annonce().motif().enAnglais(),
                fenetre.annonce().plage().contient(maintenant));
    }
}
