package ca.vinaitsolution.telesoin.domain.plateforme;

import java.util.List;

/**
 * Un système que la plateforme déployée utilise et qui doit figurer au registre des usages (Contrat
 * 10.26.04 c) : un système d'intelligence artificielle, ou un système qui pourrait passer pour tel et
 * dont le registre dit qu'il ne l'est pas (ADR-0020).
 *
 * <p>Décrit à partir du code en service, non saisi : le moteur est la signature que le moteur retenu
 * déclare lui-même, et sa sortie du parc aussi. Une description saisie à la main finit toujours par
 * diverger de ce qui tourne.
 *
 * @param cle                clé stable; son nom, sa finalité, ses sources et sa fiche se lisent dans les
 *                           libellés traduits
 * @param module             module dont relève le système
 * @param moteur             signature du moteur en service (modèle et version, ou jeu de règles)
 * @param transmetHorsDuParc des données quittent-elles l'infrastructure de l'établissement ?
 * @param assujettissement   ce qui le soumet, ou non, à l'autorisation de l'organisme
 */
public record SystemeDIa(String cle, CleDeModule module, String moteur, boolean transmetHorsDuParc,
                         AssujettissementALAutorisationIa assujettissement) {

    /**
     * Résultats produits, limites connues, processus et décisions influencés (Devis 21.2), supervision
     * humaine (21.8) et évaluation (21.7), dans l'ordre de la fiche.
     */
    public static final List<String> RUBRIQUES_DE_LA_FICHE =
            List.of("resultats", "limites", "decisions", "supervision", "evaluation");

    public SystemeDIa {
        if (cle == null || cle.isBlank() || module == null || moteur == null || moteur.isBlank()
                || assujettissement == null) {
            throw new AutorisationIaInvalide("refus.domaine.plateforme.systeme-ia-declare-cle-module-moteur-soumet",
                    "Un système d'IA déclare sa clé, son module, son moteur et ce qui le soumet à "
                    + "l'autorisation.");
        }
    }

    /** Un système que son module soumet à l'autorisation, quel que soit son moteur. */
    public SystemeDIa(String cle, CleDeModule module, String moteur, boolean transmetHorsDuParc) {
        this(cle, module, moteur, transmetHorsDuParc, AssujettissementALAutorisationIa.PAR_SON_MODULE);
    }

    /** Le nom du système tel que l'organisme le lit à l'écran et dans l'inventaire. */
    public String cleNom() {
        return cleDeRubrique("nom");
    }

    public String cleFinalite() {
        return cleDeRubrique("finalite");
    }

    public String cleSources() {
        return cleDeRubrique("sources");
    }

    /**
     * Les rubriques de la fiche du système (Devis 21.2), au-delà de la finalité et des données : chacune
     * est un libellé traduit, exigé au démarrage comme la finalité — une fiche incomplète ne se découvre
     * pas le jour où l'organisme la demande.
     */
    public List<String> clesDeLaFiche() {
        return RUBRIQUES_DE_LA_FICHE.stream().map(this::cleDeRubrique).toList();
    }

    /** @param rubrique nom, finalité, sources, ou l'une de {@link #RUBRIQUES_DE_LA_FICHE} */
    public String cleDeRubrique(String rubrique) {
        return "ia.systeme." + cle + "." + rubrique;
    }

    /** @param moduleSoumis le descripteur de son module exige l'autorisation */
    public boolean estSoumisALAutorisation(boolean moduleSoumis) {
        return assujettissement.soumet(moduleSoumis);
    }
}
