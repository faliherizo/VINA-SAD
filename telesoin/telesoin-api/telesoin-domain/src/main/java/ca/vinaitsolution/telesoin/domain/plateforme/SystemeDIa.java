package ca.vinaitsolution.telesoin.domain.plateforme;

/**
 * Un système que la plateforme déployée utilise et qui doit figurer au registre des usages (Contrat
 * 10.26.04 c) : un système d'intelligence artificielle, ou un système qui pourrait passer pour tel et
 * dont le registre dit qu'il ne l'est pas (ADR-0020).
 *
 * <p>Décrit à partir du code en service, non saisi : le moteur est la signature que le système
 * déclare lui-même, et sa sortie du parc aussi. Une description saisie à la main finit toujours par
 * diverger de ce qui tourne.
 *
 * @param cle                clé stable; ses finalité et sources se lisent dans les libellés traduits
 * @param module             module dont relève le système
 * @param moteur             signature du moteur en service (modèle et version, ou jeu de règles)
 * @param transmetHorsDuParc des données quittent-elles l'infrastructure de l'établissement ?
 * @param assujettissement   ce qui le soumet, ou non, à l'autorisation de l'organisme
 */
public record SystemeDIa(String cle, CleDeModule module, String moteur, boolean transmetHorsDuParc,
                         AssujettissementALAutorisationIa assujettissement) {

    public SystemeDIa {
        if (cle == null || cle.isBlank() || module == null || moteur == null || moteur.isBlank()
                || assujettissement == null) {
            throw new AutorisationIaInvalide(
                    "Un système d'IA déclare sa clé, son module, son moteur et ce qui le soumet à l'autorisation.");
        }
    }

    /** Un système que son module soumet à l'autorisation, quel que soit son moteur. */
    public SystemeDIa(String cle, CleDeModule module, String moteur, boolean transmetHorsDuParc) {
        this(cle, module, moteur, transmetHorsDuParc, AssujettissementALAutorisationIa.PAR_SON_MODULE);
    }

    public String cleFinalite() {
        return "ia.systeme." + cle + ".finalite";
    }

    public String cleSources() {
        return "ia.systeme." + cle + ".sources";
    }

    /** @param moduleSoumis le descripteur de son module exige l'autorisation */
    public boolean estSoumisALAutorisation(boolean moduleSoumis) {
        return assujettissement.soumet(moduleSoumis);
    }
}
