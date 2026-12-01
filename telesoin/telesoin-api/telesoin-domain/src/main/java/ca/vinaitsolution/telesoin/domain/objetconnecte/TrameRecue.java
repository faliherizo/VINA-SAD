package ca.vinaitsolution.telesoin.domain.objetconnecte;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

/**
 * Trame reçue d'un objet connecté, avant tout décodage.
 *
 * <p>Elle est conservée telle quelle. C'est ce qui permet, des mois plus tard, de rejouer un
 * décodage après correction d'un défaut : sans la trame d'origine, une erreur de décodeur est
 * définitive, et les mesures fausses qu'elle a produites restent au dossier sans qu'on puisse les
 * rétablir.
 *
 * <p>Deux formes coexistent selon le format : une charge binaire pour GATT, Cayenne LPP et Zigbee ;
 * une charge JSON déjà structurée pour MQTT et les rappels HTTPS. Elles sont portées côte à côte
 * plutôt que fondues en une chaîne unique — encoder du binaire en base64 pour le remettre dans un
 * champ texte ferait perdre la distinction au premier coup d'œil.
 */
public record TrameRecue(String numeroDeSerieAppareil, String codeModele, byte[] charge,
                         Map<String, String> champs, Instant recueA) {

    public TrameRecue {
        if (numeroDeSerieAppareil == null || numeroDeSerieAppareil.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.trame-porte-toujours-numero-serie-appareil-qui",
                    "Une trame porte toujours le numéro de série de l'appareil qui l'a émise : "
                            + "c'est par lui que l'usager est retrouvé.");
        }
        if (codeModele == null || codeModele.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.modele-obligatoire-sans-lui-aucun-decodeur-peut",
                    "Le modèle est obligatoire : sans lui, aucun décodeur ne peut être choisi.");
        }
        if (recueA == null) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.horodatage-reception-obligatoire",
                    "L'horodatage de réception est obligatoire.");
        }
        boolean sansCharge = charge == null || charge.length == 0;
        boolean sansChamps = champs == null || champs.isEmpty();
        if (sansCharge && sansChamps) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.trame-vide-transporte-rien-decoder",
                    "Une trame vide ne transporte rien à décoder.");
        }
        charge = charge == null ? new byte[0] : charge.clone();
        champs = champs == null ? Map.of() : Map.copyOf(champs);
        codeModele = codeModele.trim().toUpperCase();
    }

    @Override
    public byte[] charge() {
        return charge.clone();
    }

    public Optional<String> champ(String nom) {
        return Optional.ofNullable(champs.get(nom));
    }

    public boolean estBinaire() {
        return charge.length > 0;
    }

    /**
     * Les enregistrements ne comparent pas les tableaux par contenu ; deux trames identiques
     * seraient donc tenues pour différentes. Redéfini pour que la déduplication soit possible.
     */
    @Override
    public boolean equals(Object autre) {
        if (this == autre) {
            return true;
        }
        if (!(autre instanceof TrameRecue trame)) {
            return false;
        }
        return numeroDeSerieAppareil.equals(trame.numeroDeSerieAppareil)
                && codeModele.equals(trame.codeModele)
                && java.util.Arrays.equals(charge, trame.charge)
                && champs.equals(trame.champs)
                && recueA.equals(trame.recueA);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(numeroDeSerieAppareil, codeModele,
                java.util.Arrays.hashCode(charge), champs, recueA);
    }

    @Override
    public String toString() {
        return "TrameRecue[appareil=%s, modele=%s, %d octets, %d champs]"
                .formatted(numeroDeSerieAppareil, codeModele, charge.length, champs.size());
    }
}
