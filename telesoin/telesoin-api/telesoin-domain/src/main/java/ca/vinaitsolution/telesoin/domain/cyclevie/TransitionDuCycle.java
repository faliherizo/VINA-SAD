package ca.vinaitsolution.telesoin.domain.cyclevie;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;

/**
 * Passage autorisé d'un état à un autre, réservé à qui détient la permission.
 *
 * <p>Le même code peut partir de plusieurs états (« Terminer » depuis « À faire » comme depuis
 * « En cours ») : une transition s'identifie par son code <em>et</em> son état de départ.
 */
public record TransitionDuCycle(String code, String libelle, String de, String vers, String permission,
                                boolean motifExige) {

    public TransitionDuCycle {
        DefinitionDeCycleDeVie.exigerCode(code, "de transition");
        if (libelle == null || libelle.isBlank()) {
            throw new CycleDeVieInvalide("refus.domaine.cyclevie.transition-porte-libelle",
                    "La transition « {{code}} » porte un libellé.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        if (de == null || vers == null || de.equals(vers)) {
            throw new CycleDeVieInvalide("refus.domaine.cyclevie.transition-relie-deux-etats-distincts",
                    "La transition « {{code}} » relie deux états distincts.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        if (permission == null || permission.isBlank()) {
            throw new CycleDeVieInvalide("refus.domaine.cyclevie.transition-reservee-permission",
                    "La transition « {{code}} » est réservée à une permission.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        libelle = libelle.strip();
    }
}
