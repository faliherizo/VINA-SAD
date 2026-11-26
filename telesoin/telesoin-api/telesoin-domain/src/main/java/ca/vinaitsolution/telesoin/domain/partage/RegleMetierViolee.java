package ca.vinaitsolution.telesoin.domain.partage;

import java.util.Optional;

/** Violation d'une invariante métier. Jamais un code d'erreur, jamais un {@code null} silencieux. */
public class RegleMetierViolee extends RuntimeException implements RefusMotive {

    /** Nul pour un refus rédigé seulement en français. */
    private final MotifDeRefus motif;

    public RegleMetierViolee(String message) {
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
    public RegleMetierViolee(String cle, String gabarit, ParametreDeRefus... parametres) {
        this(MotifDeRefus.de(cle, gabarit, parametres));
    }

    public RegleMetierViolee(MotifDeRefus motif) {
        super(motif.enFrancais());
        this.motif = motif;
    }

    @Override
    public Optional<MotifDeRefus> motif() {
        return Optional.ofNullable(motif);
    }
}
