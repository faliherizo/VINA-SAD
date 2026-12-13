package ca.vinaitsolution.telesoin.infrastructure.facturationusagers;

import ca.vinaitsolution.telesoin.application.facturationusagers.ReleveARediger;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDAvoir;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDeLaCloture;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDesTotaux;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDuReleve;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDuType;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.domain.facturationusagers.EffectifsDuMois;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import java.util.ArrayList;
import java.util.List;

/**
 * Le contenu d'un relevé, rubrique par rubrique, dans la langue de l'export (US-630, ADR-0250) : le CSV et le PDF
 * écrivent les mêmes rubriques, dans le même ordre, sous les mêmes libellés ({@code document.releve-facturation.*}).
 */
final class RubriquesDuReleve {

    static final String PREFIXE = "document.releve-facturation.";

    /** Une rubrique : son libellé et sa valeur, déjà écrite. */
    record Rubrique(String libelle, String valeur) {
    }

    private final TraductionDesLibelles traduction;
    private final LangueDeLibelle langue;

    RubriquesDuReleve(TraductionDesLibelles traduction, LangueDeLibelle langue) {
        this.traduction = traduction;
        this.langue = langue;
    }

    /** Le libellé dans la langue de l'export, à défaut en français. */
    String libelle(String cle) {
        return traduction.traduire(PREFIXE + cle, langue).or(() -> traduction.traduire(PREFIXE + cle))
                .orElseThrow(() -> new IllegalStateException("Libellé non livré : " + PREFIXE + cle));
    }

    List<Rubrique> entete(VueDuReleve releve) {
        VueDesTotaux totaux = releve.totaux();
        List<Rubrique> rubriques = new ArrayList<>();
        rubriques.add(rubrique("etablissement", totaux.etablissement()));
        rubriques.add(rubrique("mois", totaux.mois()));
        rubriques.add(rubrique("modele", libelle("modele." + totaux.modele())));
        rubriques.add(rubrique("annee-du-contrat", String.valueOf(totaux.anneeDuContrat())));
        rubriques.add(rubrique("version-de-la-grille", String.valueOf(totaux.versionDeLaGrille())));
        rubriques.add(rubrique("etat", libelle("etat." + releve.etat().name())));
        return rubriques;
    }

    List<Rubrique> effectifs(EffectifsDuMois effectifs) {
        return List.of(rubrique("actifs-au-debut", String.valueOf(effectifs.actifsAuDebut())),
                rubrique("nouveaux", String.valueOf(effectifs.nouveaux())),
                rubrique("termines", String.valueOf(effectifs.termines())),
                rubrique("actifs-a-la-fin", String.valueOf(effectifs.actifsALaFin())),
                rubrique("bascules-en-long-terme", String.valueOf(effectifs.basculesEnLongTerme())));
    }

    List<Rubrique> type(VueDuType type) {
        return List.of(rubrique("facturables", String.valueOf(type.facturables())),
                rubrique("cout-unitaire-annuel", montant(type.coutUnitaireAnnuel())),
                rubrique("montant", montant(type.montant())),
                rubrique("cumul-usagers-mois", String.valueOf(type.cumulUsagersMois())),
                rubrique("volume-annuel", nombre(type.volumeAnnuel())),
                rubrique("consommation", type.consommation() == null ? libelle("sans-valeur")
                        : type.consommation() + " %"),
                rubrique("ecart-au-prorata", nombre(type.ecartAuProrata())),
                rubrique("alerte", libelle(type.alerte() ? "oui" : "non")));
    }

    List<Rubrique> montants(VueDuReleve releve) {
        return List.of(rubrique("montant-total", montant(releve.totaux().montantTotal())),
                rubrique("total-des-avoirs", montant(releve.totalDesAvoirs())),
                rubrique("montant-net", montant(releve.montantNet())));
    }

    /** La clôture, ou rien tant que le mois est provisoire. */
    List<Rubrique> cloture(VueDuReleve releve) {
        VueDeLaCloture cloture = releve.cloture();
        if (cloture == null) {
            return List.of();
        }
        return List.of(rubrique("clos-le", cloture.closLe().toString()), rubrique("clos-par", cloture.closPar()),
                rubrique("empreinte", cloture.empreinte()),
                rubrique("integre", libelle(cloture.integre() ? "oui" : "non")));
    }

    Rubrique avoir(VueDAvoir avoir) {
        return new Rubrique(libelle("avoir").replace("{{numero}}", String.valueOf(avoir.numero())),
                montant(avoir.montant()) + " — " + avoir.motif());
    }

    /** La mention qui dit au lecteur ce que le document contient, et ce qu'il ne contient pas. */
    String mention(ReleveARediger releve) {
        return libelle(releve.detaille() ? "mention.detail" : "mention.totaux");
    }

    private Rubrique rubrique(String cle, String valeur) {
        return new Rubrique(libelle(cle), valeur);
    }

    private String montant(String montant) {
        return montant == null ? libelle("sans-valeur") : montant + " $";
    }

    private String nombre(Long nombre) {
        return nombre == null ? libelle("sans-valeur") : String.valueOf(nombre);
    }
}
