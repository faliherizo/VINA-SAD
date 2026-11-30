package ca.vinaitsolution.telesoin.application.dossier;

import ca.vinaitsolution.telesoin.application.chronologie.LectureDUneRubrique;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLaChronologie.Entree;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLaChronologie.Nature;
import ca.vinaitsolution.telesoin.application.sante.VoletsFacultatifsDeLaChronologie;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotSyntheses;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesures;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.ArrayList;
import java.util.List;

/**
 * Ce que le télésuivi verse à la chronologie du dossier (ADR-0166) : les mesures, les alertes et les synthèses de l'aide
 * à l'interprétation. Plafonnées à l'écran, entières à l'export.
 */
public class VoletsDuTelesuivi implements VoletsFacultatifsDeLaChronologie {

    private static final int MESURES_MAXIMUM = 60;
    private static final int ALERTES_MAXIMUM = 30;
    private static final int SYNTHESES_MAXIMUM = 10;

    private final DepotMesures mesures;
    private final DepotAlertes alertes;
    private final DepotSyntheses syntheses;

    public VoletsDuTelesuivi(DepotMesures mesures, DepotAlertes alertes, DepotSyntheses syntheses) {
        this.mesures = mesures;
        this.alertes = alertes;
        this.syntheses = syntheses;
    }

    @Override
    public List<Entree> recentes(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return entrees(mesures.dernieresMesures(contexte, usager, MESURES_MAXIMUM),
                alertes.parUsager(contexte, usager, ALERTES_MAXIMUM),
                syntheses.parUsager(contexte, usager, SYNTHESES_MAXIMUM));
    }

    @Override
    public List<Entree> toutes(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return entrees(LectureDUneRubrique.parPages(page -> mesures.duDossierParPage(contexte, usager, page)),
                LectureDUneRubrique.parPages(page -> alertes.duDossierParPage(contexte, usager, page)),
                LectureDUneRubrique.parPages(page -> syntheses.duDossierParPage(contexte, usager, page)));
    }

    private static List<Entree> entrees(List<Mesure> lesMesures, List<Alerte> lesAlertes,
                                        List<SyntheseClinique> lesSyntheses) {
        List<Entree> entrees = new ArrayList<>();
        lesMesures.forEach(mesure -> entrees.add(entree(mesure)));
        lesAlertes.forEach(alerte -> entrees.add(entree(alerte)));
        lesSyntheses.forEach(synthese -> entrees.add(entree(synthese)));
        return List.copyOf(entrees);
    }

    private static Entree entree(Mesure mesure) {
        return new Entree(mesure.identifiant().toString(), Nature.MESURE,
                Nature.MESURE.libelle(), mesure.parametre().libelle(),
                "%s %s".formatted(mesure.valeur(), mesure.unite().symbole()),
                mesure.priseA(), mesure.recueA(), mesure.modeCollecte().libelle());
    }

    private static Entree entree(Alerte alerte) {
        return new Entree(alerte.identifiant().toString(), Nature.ALERTE,
                Nature.ALERTE.libelle(), alerte.motif(),
                "%s — %s".formatted(alerte.niveau().name(), alerte.etat().name()),
                alerte.genereeA(), alerte.genereeA(), "règle " + alerte.codeRegle());
    }

    private static Entree entree(SyntheseClinique synthese) {
        return new Entree(synthese.identifiant().toString(), Nature.INTERPRETATION,
                Nature.INTERPRETATION.libelle(), synthese.niveau().libelle(),
                synthese.etatLisible(), synthese.redigeeA(), synthese.redigeeA(),
                synthese.signature());
    }
}
