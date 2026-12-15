package ca.vinaitsolution.telesoin.application.plateforme.vhp;

import ca.vinaitsolution.telesoin.domain.plateforme.vhp.EtatDesModulesVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.EtatDuModuleVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.LocataireVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.ManifesteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.PublicationDuManifesteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.PublicationVhpImpossible;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * La plateforme VHP en mémoire, fidèle au contrat que {@code plateforme-api} tient : un tenant inconnu a son module
 * inactif, une version antérieure du manifeste est ignorée, la même version est remplacée.
 */
public class PlateformeVhpEnMemoire implements EtatDesModulesVhp, PublicationDuManifesteVhp {

    private final Set<LocataireVhp> actifs = new HashSet<>();
    private ManifesteVhp publie;
    private boolean enPanne;
    private int lectures;

    public void activer(LocataireVhp locataire) {
        actifs.add(locataire);
    }

    public void desactiver(LocataireVhp locataire) {
        actifs.remove(locataire);
    }

    public void enPanne(boolean panne) {
        enPanne = panne;
    }

    public int lectures() {
        return lectures;
    }

    public Optional<ManifesteVhp> manifeste() {
        return Optional.ofNullable(publie);
    }

    @Override
    public EtatDuModuleVhp etat(LocataireVhp locataire) {
        lectures++;
        if (enPanne) {
            return EtatDuModuleVhp.INVERIFIABLE;
        }
        return actifs.contains(locataire) ? EtatDuModuleVhp.ACTIF : EtatDuModuleVhp.INACTIF;
    }

    @Override
    public Resultat publier(ManifesteVhp manifeste) {
        if (enPanne) {
            throw new PublicationVhpImpossible("Plateforme VHP en panne.");
        }
        if (publie != null && Arrays.compare(segments(manifeste), segments(publie)) < 0) {
            return Resultat.IGNORE_ANTERIEUR;
        }
        publie = manifeste;
        return Resultat.ENREGISTRE;
    }

    private static int[] segments(ManifesteVhp manifeste) {
        return Arrays.stream(manifeste.identite().version().split("\\.")).mapToInt(Integer::parseInt).toArray();
    }
}
