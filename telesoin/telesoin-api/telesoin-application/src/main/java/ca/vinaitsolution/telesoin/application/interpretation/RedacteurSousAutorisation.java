package ca.vinaitsolution.telesoin.application.interpretation;

import ca.vinaitsolution.telesoin.domain.interpretation.DonneesAInterpreter;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpreteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIaRequise;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import java.util.Optional;

/**
 * Le rédacteur configuré, tel que chaque établissement a le droit de s'en servir (FONC-S13, ADR-0020).
 *
 * <p>L'aide à l'interprétation relève du dossier de santé, non du module d'IA : son rédacteur par
 * défaut applique des règles déclarées, et un établissement qui n'a autorisé aucune IA doit la garder.
 * Mais quand la plateforme confie la rédaction à un modèle, chaque lecture est un usage d'IA, et la
 * garde des modules ne la voit pas. Elle passe donc par ici : le même registre que le module d'IA,
 * consulté au jour de l'établissement (DYN-05), avant tout assemblage de données.
 *
 * <p>Seule la <em>production</em> est gardée. Relire, statuer, retenir une suite ne sollicitent aucun
 * rédacteur : une lecture déjà produite reste au dossier et à la file de revue quel que soit le sort de
 * l'autorisation (10.26.03 n'est jamais rétroactif).
 */
public class RedacteurSousAutorisation {

    /** Dit à la personne qui demande une lecture, devant la raison que le registre donne. */
    static final String USAGE_REFUSE = "Le rédacteur configuré est un modèle d'intelligence artificielle, et "
            + "aucune nouvelle lecture ne peut en être demandée ici";

    private final InterpreteClinique interprete;
    private final DepotAutorisationsIa autorisations;
    private final CalendrierDesEtablissements calendrier;

    public RedacteurSousAutorisation(InterpreteClinique interprete, DepotAutorisationsIa autorisations,
                                     CalendrierDesEtablissements calendrier) {
        this.interprete = interprete;
        this.autorisations = autorisations;
        this.calendrier = calendrier;
    }

    /**
     * Pourquoi cet établissement ne peut pas, aujourd'hui, faire rédiger une lecture; vide s'il le peut.
     *
     * <p>Un jeu de règles n'est jamais empêché : ce n'est pas de l'IA, et le registre n'a rien à en dire.
     */
    public Optional<String> empechementPour(IdentifiantEtablissement etablissement) {
        if (!interprete.estFondeSurUnModele()) {
            return Optional.empty();
        }
        return autorisations.de(etablissement).empechementLe(calendrier.aujourdHui(etablissement));
    }

    /** @throws AutorisationIaRequise avec la raison, si un modèle rédige et qu'aucune autorisation n'est en vigueur */
    public void exigerPour(IdentifiantEtablissement etablissement) {
        if (interprete.estFondeSurUnModele()) {
            autorisations.de(etablissement).exigerPourLUsageLe(calendrier.aujourdHui(etablissement), USAGE_REFUSE);
        }
    }

    public SyntheseClinique.Redaction rediger(DonneesAInterpreter donnees) {
        return interprete.rediger(donnees);
    }

    public String signature() {
        return interprete.signature();
    }

    public boolean transmetHorsDuParc() {
        return interprete.transmetHorsDuParc();
    }

    public boolean estFondeSurUnModele() {
        return interprete.estFondeSurUnModele();
    }
}
