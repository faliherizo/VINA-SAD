package ca.vinaitsolution.telesoin.domain.cyclevie;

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
            throw new CycleDeVieInvalide("La transition « %s » porte un libellé.".formatted(code));
        }
        if (de == null || vers == null || de.equals(vers)) {
            throw new CycleDeVieInvalide("La transition « %s » relie deux états distincts.".formatted(code));
        }
        if (permission == null || permission.isBlank()) {
            throw new CycleDeVieInvalide("La transition « %s » est réservée à une permission.".formatted(code));
        }
        libelle = libelle.strip();
    }
}
