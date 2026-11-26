package ca.vinaitsolution.telesoin.domain.partage;

import java.util.Optional;

/** Accès refusé par le contrôle d'autorisation du domaine (refus par défaut). */
public class AccesRefuse extends RuntimeException implements RefusMotive {

    /** Nul pour un refus rédigé seulement en français. */
    private final MotifDeRefus motif;

    public AccesRefuse(String message) {
        super(message);
        this.motif = null;
    }

    /**
     * Un refus traduisible (critère 1.2, ADR-0123) : le message reste le texte français.
     *
     * @param cle        la clé du refus dans {@code i18n/refus_<langue>.properties}
     * @param gabarit    le texte français, ses paramètres écrits {@code {{nom}}}
     * @param parametres les données citées
     */
    public AccesRefuse(String cle, String gabarit, ParametreDeRefus... parametres) {
        this(MotifDeRefus.de(cle, gabarit, parametres));
    }

    public AccesRefuse(MotifDeRefus motif) {
        super(motif.enFrancais());
        this.motif = motif;
    }

    @Override
    public Optional<MotifDeRefus> motif() {
        return Optional.ofNullable(motif);
    }
}
