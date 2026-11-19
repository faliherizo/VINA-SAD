package ca.vinaitsolution.telesoin.domain.journal;

import java.util.Optional;

/**
 * Vérification d'une chaîne d'entrées, maillon après maillon, par rang croissant (ADR-0013).
 *
 * <p>Elle s'arrête à la <strong>première</strong> rupture : au-delà, chaque entrée paraîtrait
 * rompue elle aussi, et la liste masquerait l'endroit qui compte. Elle se nourrit par lots, pour
 * vérifier des millions d'entrées sans les tenir en mémoire.
 */
public final class VerificationDeLaChaine {

    private final FonctionDEmpreinte fonction;
    private final TeteDeChaine depart;
    private TeteDeChaine derniere;
    private Rupture rupture;

    public VerificationDeLaChaine(FonctionDEmpreinte fonction) {
        this(fonction, TeteDeChaine.origine());
    }

    /**
     * Vérification qui repart d'une ancre (ADR-0036) : après l'épuration du début du journal, la
     * première entrée restante doit suivre exactement la dernière entrée retirée.
     */
    public VerificationDeLaChaine(FonctionDEmpreinte fonction, TeteDeChaine depart) {
        this.fonction = fonction;
        this.depart = depart;
        this.derniere = depart;
    }

    /** Examine le maillon suivant; faux dès que la chaîne est rompue, à ce maillon ou avant. */
    public boolean examiner(MaillonDuJournal maillon) {
        if (rupture != null) {
            return false;
        }
        if (maillon.rang() != derniere.rang() + 1) {
            return rompre(maillon, MotifDeRupture.ENTREE_MANQUANTE);
        }
        if (!maillon.precedente().equals(derniere.empreinte())) {
            return rompre(maillon, MotifDeRupture.CHAINAGE_ROMPU);
        }
        if (!maillon.estIntegre(fonction)) {
            return rompre(maillon, MotifDeRupture.CONTENU_ALTERE);
        }
        derniere = maillon.commeTete();
        return true;
    }

    /** Compare la fin de la chaîne parcourue à la tête enregistrée : révèle une fin tronquée. */
    public void conclure(TeteDeChaine teteEnregistree) {
        if (rupture == null && teteEnregistree.rang() > derniere.rang()) {
            rupture = new Rupture(derniere.rang() + 1, MotifDeRupture.FIN_TRONQUEE, null);
        }
    }

    /** Entrées vérifiées depuis le point de départ : l'origine, ou l'ancre d'une épuration. */
    public long entreesVerifiees() {
        return derniere.rang() - depart.rang();
    }

    /** Dernier maillon reconnu intègre : l'empreinte à conserver hors de la base pour l'ancrer. */
    public TeteDeChaine derniereVerifiee() {
        return derniere;
    }

    public Optional<Rupture> rupture() {
        return Optional.ofNullable(rupture);
    }

    private boolean rompre(MaillonDuJournal maillon, MotifDeRupture motif) {
        rupture = new Rupture(maillon.rang(), motif, maillon.entree().survenuA());
        return false;
    }
}
