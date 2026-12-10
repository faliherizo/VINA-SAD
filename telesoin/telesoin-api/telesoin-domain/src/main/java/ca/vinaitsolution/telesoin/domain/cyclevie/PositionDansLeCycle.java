package ca.vinaitsolution.telesoin.domain.cyclevie;

/**
 * Où en est une instance : son état, et la version du cycle sous laquelle elle a été ouverte.
 *
 * <p>La version est retenue pour la vie de l'instance (FONC-T05) : une tâche ouverte sous la
 * version 2 garde les transitions de la version 2, même après la publication d'une version 3.
 */
public record PositionDansLeCycle(String etat, int version) {

    public PositionDansLeCycle {
        DefinitionDeCycleDeVie.exigerCode(etat, "d'état");
        if (version < 1) {
            throw new CycleDeVieInvalide("refus.domaine.cyclevie.position-retient-version-publiee",
                    "Une position retient une version publiée.");
        }
    }

    public static PositionDansLeCycle initiale(DefinitionDeCycleDeVie definition) {
        return new PositionDansLeCycle(definition.contenu().etatInitial(), definition.version());
    }
}
