package ca.vinaitsolution.telesoin.domain.interpretation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;

/**
 * Piste d'explication proposée pour ce qui a été observé — <strong>jamais un diagnostic</strong>.
 *
 * <p>La distinction n'est pas de vocabulaire, elle est structurelle : une piste ne peut exister sans
 * au moins un <em>élément à vérifier</em>. Une hypothèse qu'on n'a rien à vérifier pour confirmer
 * est une conclusion déguisée, et c'est précisément la forme qu'un modèle de langage produit
 * spontanément. Le domaine refuse cette forme, de sorte qu'aucun rédacteur — humain, règle locale ou
 * modèle — ne puisse la faire entrer dans un dossier.
 *
 * <p>La {@link Certitude} est déclarée par le rédacteur et n'est pas un calcul : elle est présentée
 * comme telle à l'écran. Un pourcentage donnerait une apparence de mesure à ce qui n'en est pas une.
 */
public record PisteClinique(String intitule, String raisonnement, Certitude certitude,
                            List<String> elementsAVerifier) {

    public PisteClinique {
        if (intitule == null || intitule.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.interpretation.piste-clinique-porte-intitule",
                    "Une piste clinique porte un intitulé.");
        }
        if (raisonnement == null || raisonnement.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.interpretation.piste-clinique-expose-raisonnement-qui-conduit-sans",
                    "Une piste clinique expose le raisonnement qui y conduit, sans quoi elle ne peut "
                            + "être ni contestée ni retenue.");
        }
        if (certitude == null) {
            throw new RegleMetierViolee("refus.domaine.interpretation.degre-certitude-piste-obligatoire",
                    "Le degré de certitude d'une piste est obligatoire.");
        }
        elementsAVerifier = elementsAVerifier == null ? List.of() : List.copyOf(elementsAVerifier);
        if (elementsAVerifier.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.interpretation.piste-sans-element-verifier-diagnostic-deguise-plateforme",
                    "Une piste sans élément à vérifier est un diagnostic déguisé : la plateforme "
                            + "aide à interpréter, elle ne conclut pas.");
        }
        // Les éléments nuls sont déjà écartés par List.copyOf, qui lève avant d'arriver ici ;
        // seule la vacuité reste à vérifier — un « à vérifier : &nbsp; » a l'air d'exister.
        if (elementsAVerifier.stream().anyMatch(String::isBlank)) {
            throw new RegleMetierViolee("refus.domaine.interpretation.element-verifier-peut-etre-vide",
                    "Un élément à vérifier ne peut être vide.");
        }
        intitule = intitule.strip();
        raisonnement = raisonnement.strip();
    }

    /** Degré de confiance déclaré, en mots — jamais en pourcentage. */
    public enum Certitude {
        FAIBLE("Piste faible"),
        MODEREE("Piste modérée"),
        ELEVEE("Piste appuyée");

        private final String libelle;

        Certitude(String libelle) {
            this.libelle = libelle;
        }

        public String libelle() {
            return libelle;
        }
    }
}
