package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLaChronologie.Entree;
import ca.vinaitsolution.telesoin.application.sante.VoletsFacultatifsDeLaChronologie;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.util.List;

/**
 * Les volets du télésuivi dans la chronologie du dossier, seulement si l'établissement a la télésurveillance
 * (ADR-0166). Sans elle, ses données restent en base et reviennent à la réactivation, comme toute fonction d'un
 * module désactivé.
 */
final class VoletsDuTelesuiviGardes implements VoletsFacultatifsDeLaChronologie {

    private static final CleDeModule TELESURVEILLANCE = new CleDeModule("telesurveillance");

    private final GardeDesModules garde;
    private final VoletsFacultatifsDeLaChronologie telesuivi;

    VoletsDuTelesuiviGardes(GardeDesModules garde, VoletsFacultatifsDeLaChronologie telesuivi) {
        this.garde = garde;
        this.telesuivi = telesuivi;
    }

    @Override
    public List<Entree> recentes(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return garde.estActif(contexte, TELESURVEILLANCE) ? telesuivi.recentes(contexte, usager) : List.of();
    }

    @Override
    public List<Entree> toutes(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return garde.estActif(contexte, TELESURVEILLANCE) ? telesuivi.toutes(contexte, usager) : List.of();
    }
}
