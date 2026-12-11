package ca.vinaitsolution.telesoin.application.bdd.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.application.alerte.DelaisDePriseEnCharge;
import ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai;
import ca.vinaitsolution.telesoin.application.intervention.SeuilDeNoteTardive;
import ca.vinaitsolution.telesoin.application.organisation.GererLesParametresLocaux;
import ca.vinaitsolution.telesoin.application.organisation.GererLesParametresLocaux.VueModuleLocal;
import ca.vinaitsolution.telesoin.application.planification.RegleDesConflitsDeLEtablissement;
import ca.vinaitsolution.telesoin.application.planification.SuivreLaRouteExecutee;
import ca.vinaitsolution.telesoin.application.plateforme.VueChamp;
import ca.vinaitsolution.telesoin.application.tournee.ReglesDeLaTourneeDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.organisation.CibleDeSurcharge;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.NatureDeConflit;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Mais;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Étapes de « Les paramètres SAD réglables par territoire et par unité » (US-613, CE-01 à CE-08), sur la structure de
 * {@link ParametresSadParLieuDEssai} : les lecteurs par lieu des cinq paramètres, branchés comme en production sur
 * {@code ParametresAuLieu}, et l'administration de l'écran « Paramètres par territoire ».
 */
public class EtapesDesParametresSadParLieu {

    private static final Map<String, IdentifiantEquipe> EQUIPES = Map.of("Nuit", ParametresSadParLieuDEssai.NUIT,
            "Jour", ParametresSadParLieuDEssai.JOUR);
    private static final Map<String, IdentifiantUsager> USAGERS = Map.of("U1", ParametresSadParLieuDEssai.U1,
            "U2", ParametresSadParLieuDEssai.U2, "U3", ParametresSadParLieuDEssai.U3);

    private final ParametresSadParLieuDEssai structure = new ParametresSadParLieuDEssai();
    private Map<IdentifiantUsager, Map<NiveauAlerte, Duration>> delaisLus = Map.of();
    private List<VueModuleLocal> ecran = List.of();
    private Throwable refus;

    @Etantdonné("le paramètre {string} du module {string} vaut {string} pour l'établissement")
    public void pourLEtablissement(String cle, String module, String valeur) {
        structure.etablissement(module, cle, valeur);
    }

    @Etantdonné("le paramètre {string} du module {string} vaut {string} pour le territoire {string}")
    public void pourLeTerritoire(String cle, String module, String valeur, String territoire) {
        structure.surcharger(CibleDeSurcharge.territoire(territoire), module, cle, valeur);
    }

    @Etantdonné("le paramètre {string} du module {string} vaut {string} pour l'unité {string}")
    public void pourLUnite(String cle, String module, String valeur, String unite) {
        structure.surcharger(CibleDeSurcharge.unite(unite), module, cle, valeur);
    }

    @Etantdonné("le paramètre {string} du module {string} revient à la valeur héritée pour l'unité {string}")
    public void retourALHeritage(String cle, String module, String unite) {
        structure.surcharger(CibleDeSurcharge.unite(unite), module, cle, null);
    }

    @Alors("un chevauchement dans l'équipe {string} est un {string}")
    public void gravite(String equipe, String gravite) {
        assertThat(RegleDesConflitsDeLEtablissement.desLieux(structure.lieux())
                .pour(ParametresSadParLieuDEssai.systeme(), EQUIPES.get(equipe))
                .gravite(NatureDeConflit.CHEVAUCHEMENT).name()).isEqualTo(gravite);
    }

    @Alors("la route de l'équipe {string} tolère {int} minutes d'écart")
    public void tolerance(String equipe, int minutes) {
        assertThat(SuivreLaRouteExecutee.toleranceDesLieux(structure.lieux())
                .pour(ParametresSadParLieuDEssai.systeme(), EQUIPES.get(equipe))).hasMinutes(minutes);
    }

    @Alors("une note de {string} est tardive après {int} minutes")
    public void noteTardive(String usager, int minutes) {
        assertThat(SeuilDeNoteTardive.desLieux(structure.lieux())
                .seuil(ParametresSadParLieuDEssai.systeme(), USAGERS.get(usager))).hasMinutes(minutes);
    }

    @Quand("on lit d'un coup les délais de prise en charge de {string} et {string}")
    public void lireLesDelais(String premier, String second) {
        delaisLus = DelaisDePriseEnCharge.desLieux(structure.lieux()).parUsager(ParametresSadParLieuDEssai.systeme(),
                Set.of(USAGERS.get(premier), USAGERS.get(second)));
    }

    @Alors("une alerte {string} de {string} est à prendre en charge en {int} minutes")
    public void delai(String niveau, String usager, int minutes) {
        assertThat(delaisLus.get(USAGERS.get(usager)).get(NiveauAlerte.valueOf(niveau))).hasMinutes(minutes);
    }

    @Alors("le paquet de tournée de {string} se garde {int} heures hors ligne")
    public void dureeHorsLigne(String intervenante, int heures) {
        assertThat(ReglesDeLaTourneeDeLEtablissement.desLieux(structure.lieux())
                .pour(ParametresSadParLieuDEssai.intervenante(intervenante), intervenante).conservation())
                .hasHours(heures);
    }

    @Quand("l'administration ouvre les paramètres par territoire")
    public void ouvrir() {
        ecran = structure.gerer().lister(ParametresSadParLieuDEssai.administration());
    }

    @Alors("le module {string} y offre {string}, nommé par son libellé, au choix {string} ou {string}")
    public void offreAuChoix(String module, String cle, String premier, String second) {
        VueChamp champ = champ(module, cle);
        assertThat(champ.libelle()).isEqualTo("Libellé de parametre." + cle + ".libelle");
        assertThat(champ.choix()).containsExactly(premier, second);
    }

    @Alors("le module {string} y offre {string}")
    public void offre(String module, String cle) {
        assertThat(champ(module, cle).cle()).isEqualTo(cle);
    }

    @Mais("le module {string} n'y offre pas {string}")
    public void offrePas(String module, String cle) {
        assertThat(module(module).champs()).extracting(VueChamp::cle).doesNotContain(cle);
    }

    @Quand("l'administration fixe {string} du module {string} à {string} pour le territoire {string}")
    public void fixer(String cle, String module, String valeur, String territoire) {
        refus = catchThrowable(() -> structure.gerer().surcharger(ParametresSadParLieuDEssai.administration(), module,
                cle, new GererLesParametresLocaux.CommandeSurcharge("TERRITOIRE", territoire, valeur, null)));
    }

    @Alors("le réglage local est refusé : {string}")
    public void refuse(String motif) {
        assertThat(refus).hasMessageContaining(motif);
    }

    private VueModuleLocal module(String module) {
        return ecran.stream().filter(vue -> vue.module().equals(module)).findFirst().orElseThrow();
    }

    private VueChamp champ(String module, String cle) {
        return module(module).champs().stream().filter(champ -> champ.cle().equals(cle)).findFirst().orElseThrow();
    }
}
