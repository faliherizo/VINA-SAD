package ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp;

import ca.vinaitsolution.telesoin.domain.plateforme.vhp.EtatDesModulesVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.EtatDuModuleVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.LocataireVhp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Garde brièvement l'état lu, par tenant : l'état se demande à chaque requête, et la plateforme n'a pas à l'être.
 *
 * <p>Un état invérifiable se garde aussi, mais moins longtemps : sans cela chaque requête d'un établissement attendrait
 * le délai d'une plateforme en panne, et la panne de VHP deviendrait celle de Télésoin. Un état connu n'est jamais
 * prolongé parce que la relecture échoue : passé sa durée, une panne referme l'accès.
 */
public final class EtatDesModulesVhpEnCache implements EtatDesModulesVhp {

    static final Duration DUREE_D_UNE_PANNE = Duration.ofSeconds(10);

    private record Releve(EtatDuModuleVhp etat, Instant echeance) {
    }

    private final EtatDesModulesVhp source;
    private final Clock horloge;
    private final Duration duree;
    private final Map<LocataireVhp, Releve> releves = new ConcurrentHashMap<>();

    /** @param duree âge maximal d'un état connu : au plus, le temps qu'une désactivation met à prendre effet */
    public EtatDesModulesVhpEnCache(EtatDesModulesVhp source, Clock horloge, Duration duree) {
        this.source = source;
        this.horloge = horloge;
        this.duree = duree;
    }

    @Override
    public EtatDuModuleVhp etat(LocataireVhp locataire) {
        Releve connu = releves.get(locataire);
        if (enVigueur(connu)) {
            return connu.etat();
        }
        // « compute » : les requêtes simultanées d'un même tenant attendent une seule lecture, et non chacune la leur.
        return releves.compute(locataire, (cle, courant) -> enVigueur(courant) ? courant : relever(cle)).etat();
    }

    private boolean enVigueur(Releve releve) {
        return releve != null && horloge.instant().isBefore(releve.echeance());
    }

    private Releve relever(LocataireVhp locataire) {
        EtatDuModuleVhp etat = source.etat(locataire);
        boolean panne = etat == EtatDuModuleVhp.INVERIFIABLE && duree.compareTo(DUREE_D_UNE_PANNE) > 0;
        return new Releve(etat, horloge.instant().plus(panne ? DUREE_D_UNE_PANNE : duree));
    }
}
