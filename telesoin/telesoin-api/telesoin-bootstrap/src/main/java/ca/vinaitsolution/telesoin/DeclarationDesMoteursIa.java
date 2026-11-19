package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.domain.plateforme.LieuDeTraitement;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurDIa;
import java.util.Locale;

/**
 * Ce que la configuration déclare de chaque moteur d'IA offert (Devis 20.3, 21.4; ADR-0027).
 *
 * <p>Un moteur intégré tourne dans la plateforme : son fournisseur est la plateforme, son lieu le sien.
 * Un moteur distant déclare son fournisseur et son lieu de traitement — exigés, sans valeur par défaut :
 * une valeur par défaut affirmerait un lieu que personne n'a vérifié. Le verrou de souveraineté refuse
 * ensuite, au démarrage, tout lieu hors du Canada ({@code MoteursDIa}).
 */
final class DeclarationDesMoteursIa {

    /** Le fournisseur d'un moteur intégré : il n'y a pas de tiers. */
    static final String PLATEFORME = "plateforme (moteur intégré, aucun tiers)";

    private DeclarationDesMoteursIa() {
    }

    static MoteurDIa integre(String systeme, String signature, boolean fondeSurUnModele, boolean transmetHorsDuParc) {
        return new MoteurDIa(systeme + "-local", signature, PLATEFORME, LieuDeTraitement.dansLaPlateforme(),
                fondeSurUnModele, transmetHorsDuParc);
    }

    /**
     * @param prefixe préfixe des propriétés du système (« telesoin.assistant »), cité dans le refus
     * @param moteur  nom du moteur dans la configuration (« anthropic », « ouvert »)
     * @throws IllegalStateException si le lieu de traitement n'est pas déclaré
     */
    static LieuDeTraitement lieuDeclare(String prefixe, String moteur, String pays, String region) {
        if (pays == null || pays.isBlank() || region == null || region.isBlank()) {
            throw new IllegalStateException(("%1$s.moteur=%2$s exige %1$s.hebergement.pays et %1$s.hebergement.region — "
                    + "le pays (code ISO, « CA ») et la région où le fournisseur traite les données, tels que son "
                    + "contrat les garantit. Aucune valeur par défaut : toutes les données de l'organisme, traitements "
                    + "d'IA compris, sont traitées au Canada (Devis 20.3).").formatted(prefixe, moteur));
        }
        return new LieuDeTraitement(pays, region);
    }

    /** La clé du moteur distant : celle du système suivie du nom du moteur dans la configuration. */
    static String cleDistante(String systeme, String moteur) {
        return systeme + "-" + moteur.strip().toLowerCase(Locale.ROOT);
    }

    /**
     * Le fournisseur d'un moteur au protocole ouvert : exigé, puisque l'adresse seule ne dit pas qui reçoit
     * les données (Devis 21.4).
     *
     * @throws IllegalStateException s'il n'est pas déclaré
     */
    static String fournisseurExige(String prefixe, String fournisseur) {
        if (fournisseur == null || fournisseur.isBlank()) {
            throw new IllegalStateException(("%s.moteur=ouvert exige %s.fournisseur — le nom du fournisseur qui "
                    + "traite les données, ou de l'établissement s'il héberge le modèle (Devis 21.4).")
                    .formatted(prefixe, prefixe));
        }
        return fournisseur.strip();
    }
}
