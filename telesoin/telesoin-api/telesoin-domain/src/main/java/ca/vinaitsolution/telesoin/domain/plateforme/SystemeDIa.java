package ca.vinaitsolution.telesoin.domain.plateforme;

/**
 * Un système d'intelligence artificielle que la plateforme déployée utilise (Contrat 10.26.04 c).
 *
 * <p>Décrit à partir du code en service, non saisi : le moteur est la signature que le système
 * déclare lui-même, et sa sortie du parc aussi. Une description saisie à la main finit toujours par
 * diverger de ce qui tourne.
 *
 * @param cle                clé stable; ses finalité et sources se lisent dans les libellés traduits
 * @param module             module dont relève le système
 * @param moteur             signature du moteur en service (modèle et version, ou jeu de règles)
 * @param transmetHorsDuParc des données quittent-elles l'infrastructure de l'établissement ?
 */
public record SystemeDIa(String cle, CleDeModule module, String moteur, boolean transmetHorsDuParc) {

    public SystemeDIa {
        if (cle == null || cle.isBlank() || module == null || moteur == null || moteur.isBlank()) {
            throw new AutorisationIaInvalide("Un système d'IA déclare sa clé, son module et son moteur.");
        }
    }

    public String cleFinalite() {
        return "ia.systeme." + cle + ".finalite";
    }

    public String cleSources() {
        return "ia.systeme." + cle + ".sources";
    }
}
