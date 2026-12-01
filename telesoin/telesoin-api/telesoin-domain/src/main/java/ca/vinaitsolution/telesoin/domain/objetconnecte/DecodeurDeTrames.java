package ca.vinaitsolution.telesoin.domain.objetconnecte;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Aiguillage des trames vers le décodeur du format déclaré par le modèle.
 *
 * <p>C'est le seul point du domaine qui connaisse la correspondance format → décodeur. Un appareil
 * dont le fabricant change de format se traite en changeant sa fiche : aucune condition sur le
 * modèle n'est disséminée dans le reste du code, où elle finirait par diverger.
 *
 * <p>Le décodage est une <strong>fonction pure</strong> : il ne lit rien, n'écrit rien, et ne
 * connaît ni usager ni établissement. C'est ce qui rend éprouvable, sans base ni réseau, la partie
 * la plus subtile de l'intégration — celle où une erreur produit des valeurs plausibles et fausses.
 */
public final class DecodeurDeTrames {

    /** Champs attendus du JSON normalisé de la plateforme. */
    private static final String CHAMP_PARAMETRE = "parametre";
    private static final String CHAMP_VALEUR = "valeur";
    private static final String CHAMP_PRISE_A = "priseA";
    private static final String CHAMP_CARACTERISTIQUE = "caracteristiqueGatt";
    private static final String CHAMP_TYPE_ZONE = "typeDeZone";
    private static final String CHAMP_EVENEMENT = "evenement";

    private DecodeurDeTrames() {
    }

    public static List<LectureDecodee> decoder(ModeleAppareil modele, TrameRecue trame) {
        if (modele == null || trame == null) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.modele-trame-tous-deux-obligatoires",
                    "Le modèle et la trame sont tous deux obligatoires.");
        }
        if (!modele.code().equals(trame.codeModele())) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.trame-annonce-modele-decodage-ete-demande",
                    "La trame annonce le modèle « {{trame}} » et le décodage a été demandé pour « {{modele}} ».",
                    ParametreDeRefus.texte("trame", String.valueOf(trame.codeModele())),
                    ParametreDeRefus.texte("modele", String.valueOf(modele.code())));
        }

        List<LectureDecodee> lectures = switch (modele.format()) {
            case GATT_BINAIRE -> gatt(trame);
            case CAYENNE_LPP -> DecodeurCayenneLpp.decoder(trame.charge());
            case ZCL_IAS_ZONE -> iasZone(modele, trame);
            case JSON_TELESOIN -> jsonNormalise(trame);
            case JSON_FABRICANT -> jsonFabricant(modele, trame);
        };

        // Un appareil qui ne remonte *que* des paramètres qu'il ne déclare pas recueillir est mal
        // apparié ou mal décodé, et la mesure ne doit pas atteindre le dossier : une glycémie
        // attribuée à un thermomètre passerait toutes les vérifications suivantes.
        //
        // En revanche, un paramètre supplémentaire à côté de ceux qui sont déclarés est
        // simplement ignoré. Les appareils en émettent couramment — un capteur de mouvement
        // LoRaWAN transmet la température ambiante de la pièce dans la même trame — et rejeter
        // l'ensemble ferait taire un appareil qui fonctionne, souvent après une mise à jour de
        // micrologiciel qui ajoute une voie.
        List<LectureDecodee> retenues = lectures.stream()
                .filter(lecture -> modele.recueille(lecture.parametre()))
                .toList();

        if (retenues.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.modele-recueille-aucun-parametres-decodes-appareil-mal",
                    "Le modèle « {{modele}} » ne recueille aucun des paramètres décodés ({{util}}) : appareil mal apparié ou trame mal formée.",
                    ParametreDeRefus.texte("modele", String.valueOf(modele.code())),
                    ParametreDeRefus.texte("util", String.valueOf(lectures.stream() .map(lecture -> lecture.parametre().name()) .collect(java.util.stream.Collectors.joining(", ")))));
        }
        return retenues;
    }

    private static List<LectureDecodee> gatt(TrameRecue trame) {
        String caracteristique = trame.champ(CHAMP_CARACTERISTIQUE).orElseThrow(() ->
                new RegleMetierViolee("refus.domaine.objetconnecte.trame-gatt-doit-declarer-caracteristique-dont-provient",
                        "Une trame GATT doit déclarer la caractéristique dont elle provient : la "
                                + "même suite d'octets se lit autrement selon la caractéristique."));
        return DecodeurGattBinaire.decoder(entierDepuis(caracteristique), trame.charge());
    }

    /**
     * Décode une notification IAS Zone.
     *
     * <p>Le type de zone vient du champ transmis quand il est là. À défaut, il se déduit de ce que
     * le <strong>modèle déclare recueillir</strong> : un détecteur de chute qui omet le champ ne
     * doit pas voir son alarme interprétée comme un simple mouvement — la trame serait alors
     * refusée, ou pire, comptée comme une activité normale un jour où la personne est tombée.
     */
    private static List<LectureDecodee> iasZone(ModeleAppareil modele, TrameRecue trame) {
        String type = trame.champ(CHAMP_TYPE_ZONE).orElseGet(() ->
                modele.recueille(Parametre.CHUTE_DETECTEE) ? "CHUTE" : "MOUVEMENT");
        DecodeurZclIasZone.TypeDeZone zone;
        try {
            zone = DecodeurZclIasZone.TypeDeZone.valueOf(type.trim().toUpperCase());
        } catch (IllegalArgumentException typeInconnu) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.type-zone-ias-inconnu",
                    "Type de zone IAS inconnu : « {{type}} ».",
                    ParametreDeRefus.texte("type", String.valueOf(type)));
        }
        return DecodeurZclIasZone.decoder(zone, trame.charge());
    }

    /**
     * JSON normalisé par la plateforme : un paramètre, une valeur, un horodatage facultatif.
     *
     * <p>Un événement — chute, prise de médicament, mouvement — se déclare par {@code evenement}
     * plutôt que par une valeur numérique, car il n'a pas de grandeur : « chute = 1 » est une
     * convention de transport, pas une information clinique, et l'écrire ainsi côté fabricant
     * invite aux confusions d'unité.
     */
    private static List<LectureDecodee> jsonNormalise(TrameRecue trame) {
        Map<String, String> champs = trame.champs();

        if (champs.containsKey(CHAMP_EVENEMENT)) {
            Parametre parametre = parametreDepuis(champs.get(CHAMP_EVENEMENT));
            return List.of(new LectureDecodee(parametre, BigDecimal.ONE,
                    horodatageEventuel(champs.get(CHAMP_PRISE_A))));
        }

        String nom = champs.get(CHAMP_PARAMETRE);
        String valeur = champs.get(CHAMP_VALEUR);
        if (nom == null || valeur == null) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.json-normalise-exige-parametre-valeur-bien-evenement",
                    "Le JSON normalisé exige « parametre » et « valeur », ou bien « evenement ».");
        }

        BigDecimal nombre;
        try {
            nombre = new BigDecimal(valeur.trim().replace(',', '.'));
        } catch (NumberFormatException valeurIllisible) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.valeur-illisible",
                    "Valeur illisible : « {{valeur}} ».",
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur)));
        }

        return List.of(new LectureDecodee(parametreDepuis(nom), nombre,
                horodatageEventuel(champs.get(CHAMP_PRISE_A))));
    }

    /**
     * JSON propre au fabricant, ramené au vocabulaire de la plateforme.
     *
     * <p>Aucun fabricant ne réécrira son micrologiciel pour un projet pilote. Le refuser reviendrait
     * à n'intégrer aucun appareil réellement disponible ; la table de correspondance est donc portée
     * ici, à côté du modèle qu'elle décrit.
     */
    private static List<LectureDecodee> jsonFabricant(ModeleAppareil modele, TrameRecue trame) {
        Map<String, String> champs = trame.champs();
        List<LectureDecodee> lectures = new ArrayList<>();
        Instant priseA = horodatageEventuel(
                champs.getOrDefault("timestamp", champs.get(CHAMP_PRISE_A)));

        // Pilulier : l'ouverture d'un compartiment. Ce n'est pas une preuve d'ingestion, et le
        // domaine ne prétend pas le contraire — la fiche du modèle le dit explicitement.
        if (modele.recueille(Parametre.PRISE_MEDICAMENT)) {
            String evenement = champs.getOrDefault("event_type", champs.get("eventType"));
            if ("compartment_opened".equalsIgnoreCase(evenement)
                    || "dose_taken".equalsIgnoreCase(evenement)) {
                lectures.add(new LectureDecodee(Parametre.PRISE_MEDICAMENT, BigDecimal.ONE, priseA));
            } else if (evenement != null) {
                throw new RegleMetierViolee("refus.domaine.objetconnecte.evenement-pilulier-non-reconnu",
                        "Événement de pilulier non reconnu : « {{evenement}} ».",
                        ParametreDeRefus.texte("evenement", String.valueOf(evenement)));
            }
        }

        if (modele.recueille(Parametre.CHUTE_DETECTEE)) {
            String alerte = champs.getOrDefault("alarm_type", champs.get("alarmType"));
            if ("fall".equalsIgnoreCase(alerte) || "fall_detected".equalsIgnoreCase(alerte)) {
                lectures.add(new LectureDecodee(Parametre.CHUTE_DETECTEE, BigDecimal.ONE, priseA));
            }
        }

        if (lectures.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.aucun-champ-connu-trame-fabricant-modele",
                    "Aucun champ connu dans la trame du fabricant pour le modèle « {{modele}} ».",
                    ParametreDeRefus.texte("modele", String.valueOf(modele.code())));
        }
        return List.copyOf(lectures);
    }

    private static Parametre parametreDepuis(String nom) {
        try {
            return Parametre.valueOf(nom.trim().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException inconnu) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.parametre-inconnu",
                    "Paramètre inconnu : « {{nom}} ».",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)));
        }
    }

    private static Instant horodatageEventuel(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(valeur.trim());
        } catch (DateTimeParseException horodatageIllisible) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.horodatage-illisible-format-attendu-iso-8601-temps",
                    "Horodatage illisible : « {{valeur}} ». Le format attendu est ISO 8601 en temps universel.",
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur)));
        }
    }

    /** Accepte « 0x2A1C » comme « 10780 » : les fabricants notent l'un ou l'autre. */
    private static int entierDepuis(String valeur) {
        String texte = valeur.trim();
        try {
            return texte.toLowerCase().startsWith("0x")
                    ? Integer.parseInt(texte.substring(2), 16)
                    : Integer.parseInt(texte);
        } catch (NumberFormatException illisible) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.caracteristique-gatt-illisible",
                    "Caractéristique GATT illisible : « {{valeur}} ».",
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur)));
        }
    }
}
