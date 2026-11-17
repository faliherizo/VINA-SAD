package ca.vinaitsolution.telesoin.domain.cyclevie;

/**
 * Un état configuré par l'établissement.
 *
 * <p>Le code applicatif ne lit jamais le code de l'état : il lit sa <strong>nature</strong>, choisie
 * parmi celles que l'objet déclare (ADR-0004). Un établissement peut ainsi ajouter « En attente du
 * médecin » de nature « en cours » sans que les compteurs, les retards ni la clôture ne changent de
 * sens.
 */
public record EtatDuCycle(String code, String libelle, String nature) {

    public EtatDuCycle {
        DefinitionDeCycleDeVie.exigerCode(code, "d'état");
        if (libelle == null || libelle.isBlank()) {
            throw new CycleDeVieInvalide("L'état « %s » porte un libellé.".formatted(code));
        }
        if (nature == null || nature.isBlank()) {
            throw new CycleDeVieInvalide("L'état « %s » porte une nature.".formatted(code));
        }
        libelle = libelle.strip();
    }
}
