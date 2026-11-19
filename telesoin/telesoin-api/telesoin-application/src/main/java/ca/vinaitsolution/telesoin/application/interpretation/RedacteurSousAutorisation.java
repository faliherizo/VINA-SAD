package ca.vinaitsolution.telesoin.application.interpretation;

import ca.vinaitsolution.telesoin.application.plateforme.MoteursDIa;
import ca.vinaitsolution.telesoin.domain.interpretation.DonneesAInterpreter;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpreteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIaRequise;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.LieuDeTraitement;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurDIa;
import java.util.Optional;

/**
 * Le rédacteur que chaque établissement a retenu, tel qu'il a le droit de s'en servir (FONC-S13,
 * ADR-0020, ADR-0027).
 *
 * <p>L'aide à l'interprétation relève du dossier de santé, non du module d'IA : son rédacteur par
 * défaut applique des règles déclarées, et un établissement qui n'a autorisé aucune IA doit la garder.
 * Mais quand l'établissement confie la rédaction à un modèle, chaque lecture est un usage d'IA, et la
 * garde des modules ne la voit pas. Elle passe donc par ici : le moteur retenu au jour de
 * l'établissement (DYN-05), le même registre que le module d'IA, avant tout assemblage de données.
 *
 * <p>Seule la <em>production</em> est gardée. Relire, statuer, retenir une suite ne sollicitent aucun
 * rédacteur : une lecture déjà produite reste au dossier et à la file de revue quel que soit le sort de
 * l'autorisation (10.26.03 n'est jamais rétroactif).
 */
public class RedacteurSousAutorisation {

    /** Dit à la personne qui demande une lecture, devant la raison que le registre donne. */
    static final String USAGE_REFUSE = "Le rédacteur retenu est un modèle d'intelligence artificielle, et "
            + "aucune nouvelle lecture ne peut en être demandée ici";

    private final MoteursDIa<InterpreteClinique> redacteurs;

    public RedacteurSousAutorisation(MoteursDIa<InterpreteClinique> redacteurs) {
        this.redacteurs = redacteurs;
    }

    /** Un seul rédacteur, que tout établissement emploie : ce qu'il déclare de lui-même décide de la garde. */
    public RedacteurSousAutorisation(InterpreteClinique interprete, DepotAutorisationsIa autorisations,
                                     CalendrierDesEtablissements calendrier) {
        this(MoteursDIa.unique("interpretation", interprete, RedacteurSousAutorisation::decrire, autorisations,
                calendrier));
    }

    private static MoteurDIa decrire(InterpreteClinique interprete) {
        return new MoteurDIa("interpretation-unique", interprete.signature(), "plateforme",
                LieuDeTraitement.dansLaPlateforme(), interprete.estFondeSurUnModele(), interprete.transmetHorsDuParc());
    }

    /**
     * Pourquoi cet établissement ne peut pas, aujourd'hui, faire rédiger une lecture; vide s'il le peut.
     *
     * <p>Un jeu de règles n'est jamais empêché : ce n'est pas de l'IA, et le registre n'a rien à en dire.
     */
    public Optional<String> empechementPour(IdentifiantEtablissement etablissement) {
        return redacteurs.empechementPour(etablissement);
    }

    /** @throws AutorisationIaRequise avec la raison, si un modèle rédige et qu'aucune autorisation n'est en vigueur */
    public void exigerPour(IdentifiantEtablissement etablissement) {
        redacteurs.exigerPour(etablissement, USAGE_REFUSE);
    }

    /** Rédige avec le moteur retenu, après les verrous : la garde est refaite au moment même d'écrire. */
    public SyntheseClinique.Redaction rediger(IdentifiantEtablissement etablissement, DonneesAInterpreter donnees) {
        return redacteurs.exigerPour(etablissement, USAGE_REFUSE).rediger(donnees);
    }

    public String signature(IdentifiantEtablissement etablissement) {
        return redacteurs.instancePour(etablissement).signature();
    }

    public boolean transmetHorsDuParc(IdentifiantEtablissement etablissement) {
        return redacteurs.instancePour(etablissement).transmetHorsDuParc();
    }

    public boolean estFondeSurUnModele(IdentifiantEtablissement etablissement) {
        return redacteurs.instancePour(etablissement).estFondeSurUnModele();
    }
}
