package ca.vinaitsolution.telesoin.application.objetconnecte;

import ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.application.mesure.EnregistrerMesureRecue;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.objetconnecte.AppairageAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.CatalogueDesModeles;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DecodeurDeTrames;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DepotObjetsConnectes;
import ca.vinaitsolution.telesoin.domain.objetconnecte.LectureDecodee;
import ca.vinaitsolution.telesoin.domain.objetconnecte.ModeleAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.TrameRecue;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Réception d'une trame d'objet connecté : retrouver l'usager, décoder, enregistrer.
 *
 * <p>Ce cas d'utilisation est le seul point d'entrée des appareils. Il n'a <strong>aucun contexte
 * d'autorisation</strong>, et c'est délibéré : ce n'est pas une personne qui parle, c'est un
 * appareil. L'usager et l'établissement sont donc <em>déduits</em> de l'appairage, jamais fournis
 * par l'appelant — un appareil qui pourrait désigner son usager serait un appareil dont la
 * compromission permet d'écrire au dossier de n'importe qui.
 *
 * <p>La trame brute est <strong>archivée avant décodage</strong>, et l'archivage survit à l'échec du
 * décodage. C'est ce qui permet, des mois plus tard, de rejouer une trame après correction d'un
 * défaut de décodeur : sans elle, une erreur est définitive et les mesures fausses qu'elle a
 * produites restent au dossier sans moyen de les rétablir.
 */
public class RecevoirUneTrame {

    private final DepotObjetsConnectes depot;
    private final EnregistrerMesureRecue enregistrerMesureRecue;
    private final ConsentementsParFinalite consentements;

    public RecevoirUneTrame(DepotObjetsConnectes depot,
                            EnregistrerMesureRecue enregistrerMesureRecue,
                            ConsentementsParFinalite consentements) {
        this.depot = depot;
        this.enregistrerMesureRecue = enregistrerMesureRecue;
        this.consentements = consentements;
    }

    public record ResultatReception(String numeroDeSerie, String usager, int mesuresEnregistrees,
                                    int alertesGenerees, List<String> parametres) {
    }

    public ResultatReception executer(TrameRecue trame) {
        AppairageAppareil appairage = depot.appairageActif(trame.numeroDeSerieAppareil())
                .orElseThrow(() -> {
                    // L'archivage précède le refus : une trame venue d'un appareil non apparié est
                    // exactement ce qu'il faut pouvoir consulter pour comprendre pourquoi les
                    // mesures d'un usager n'arrivent pas.
                    depot.archiverLaTrame(trame, "INCONNU", "APPAREIL_NON_APPAIRE");
                    return new RessourceIntrouvable("refus.application.objetconnecte.aucun-appairage-actif-appareil-trame-peut-etre",
                            "Aucun appairage actif pour l'appareil « {{trame}} » : la trame ne peut être attribuée à aucun usager.",
                            ParametreDeRefus.texte("trame", String.valueOf(trame.numeroDeSerieAppareil())));
                });

        if (!appairage.codeModele().equals(trame.codeModele())) {
            depot.archiverLaTrame(trame, appairage.etablissement().code(), "MODELE_DISCORDANT");
            throw new RegleMetierViolee("refus.application.objetconnecte.appareil-apparie-comme-trame-annonce",
                    "L'appareil « {{trame}} » est apparié comme « {{appairage}} » et la trame annonce « {{trame2}} ».",
                    ParametreDeRefus.texte("trame", String.valueOf(trame.numeroDeSerieAppareil())),
                    ParametreDeRefus.texte("appairage", String.valueOf(appairage.codeModele())),
                    ParametreDeRefus.texte("trame2", String.valueOf(trame.codeModele())));
        }

        /*
         * Critère 16.18 (ADR-0028) : une révocation consignée après l'appairage produit son effet à la
         * trame suivante. La trame n'est ni décodée ni archivée — en garder le contenu serait collecter
         * ce que l'usager vient de refuser —, et le refus nomme la finalité.
         */
        consentements.exiger(appairage.etablissement(), appairage.usager(),
                TraitementSoumisAuConsentement.OBJETS_CONNECTES);

        ModeleAppareil modele = CatalogueDesModeles.parCode(appairage.codeModele())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.objetconnecte.modele-absent-catalogue",
                        "Modèle « {{appairage}} » absent du catalogue.",
                        ParametreDeRefus.texte("appairage", String.valueOf(appairage.codeModele()))));

        List<LectureDecodee> lectures;
        try {
            lectures = DecodeurDeTrames.decoder(modele, trame);
        } catch (RuntimeException decodageImpossible) {
            depot.archiverLaTrame(trame, appairage.etablissement().code(),
                    "DECODAGE_REFUSE : " + decodageImpossible.getMessage());
            throw decodageImpossible;
        }

        depot.archiverLaTrame(trame, appairage.etablissement().code(), "DECODEE");

        int alertes = 0;
        List<String> parametres = new ArrayList<>();
        for (LectureDecodee lecture : lectures) {
            // L'horodatage de l'appareil prime sur celui de la réception. C'est ce qui distingue une
            // mesure prise à l'heure mais transmise tard — défaut de réseau — d'une mesure non prise.
            Instant priseA = lecture.horodatageDeLAppareil().orElse(trame.recueA());

            var resultat = enregistrerMesureRecue.executer(new EnregistrerMesureRecue.Commande(
                    appairage.usager(), lecture.parametre(), lecture.valeur(), priseA,
                    trame.numeroDeSerieAppareil(), modeDeCollecte(modele)));

            alertes += resultat.alertesGenerees().size();
            parametres.add(lecture.parametre().name());
        }

        return new ResultatReception(trame.numeroDeSerieAppareil(), appairage.usager().toString(),
                lectures.size(), alertes, List.copyOf(parametres));
    }

    /**
     * Mode de collecte à consigner avec la mesure.
     *
     * <p>Une mesure relayée par la voix n'est pas une mesure instrumentale : la distinguer importe
     * pour l'évaluation, qui compare l'adhésion selon le mode de collecte. La confondre reviendrait
     * à créditer l'appareil d'une fiabilité qui est en réalité celle de l'usager qui lit son écran.
     */
    private static ModeCollecte modeDeCollecte(ModeleAppareil modele) {
        return modele.protocole() == ca.vinaitsolution.telesoin.domain.objetconnecte
                .ProtocoleTransport.RELAIS_HUMAIN
                ? ModeCollecte.RELAIS_TELEPHONIQUE
                : ModeCollecte.AUTOMATIQUE;
    }
}
