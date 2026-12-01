package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import java.time.Instant;
import java.util.UUID;

/**
 * Une note d'intervention signée sur l'appareil, hors ligne, telle que le serveur la reçoit (addenda 1, Q24;
 * critères 6.8, 6.9 et 4.8 du Devis, ADR-0171).
 *
 * <p>Le serveur ne reçoit pas la note « signée » sur parole : il recalcule l'empreinte du contenu reçu et la
 * compare à celle que l'appareil a figée. Le <strong>contenu canonique</strong> est une forme texte fixe, la même sur
 * l'appareil et ici, versionnée par sa première ligne; les instants y sont des millisecondes depuis l'époque, pour
 * qu'aucune différence d'écriture d'une date (fraction de seconde, fuseau) ne change l'empreinte. Le texte de la
 * note vient en dernier, tel quel : tout ce qui le précède a une forme fixe, rien de ce qu'il contient ne peut donc
 * se faire passer pour un autre champ.
 *
 * <p>L'horloge de l'appareil n'est pas fiable : la signature ne doit être datée ni dans l'avenir du serveur, ni
 * avant l'intervention qu'elle documente, à la dérive tolérée près ({@link OperationDeTerrain#DERIVE_TOLEREE}).
 * Entre ces bornes, l'instant déclaré est gardé tel quel, et l'attestation garde à côté l'instant de réception.
 */
public record NoteSigneeHorsLigne(UUID occurrence, UUID type, int dureeMinutes, Instant realiseeA, String resume,
                                  SignatureHorsLigne signature) {

    /** Première ligne du contenu canonique : la forme qu'elle désigne ne change jamais. */
    public static final String FORME = "telesoin/note-hors-ligne/v1";

    public NoteSigneeHorsLigne {
        if (occurrence == null || type == null || realiseeA == null || resume == null || signature == null) {
            throw new RegleMetierViolee("refus.domaine.tournee.note-signee-incomplete",
                    "Une note signée hors ligne porte son occurrence, son type, son texte, l'instant de "
                            + "l'intervention et sa signature.");
        }
    }

    /** La forme texte dont l'empreinte est signée, ligne par ligne. */
    public String contenuCanonique() {
        return String.join("\n", FORME,
                "occurrence=" + occurrence,
                "type=" + type,
                "dureeMinutes=" + dureeMinutes,
                "realiseeA=" + realiseeA.toEpochMilli(),
                "signataire=" + signature.signataire(),
                "signeeA=" + signature.signeeA().toEpochMilli(),
                "resume=" + resume);
    }

    /**
     * Refuse la note si celui qui la transmet n'est pas celui qui l'a signée, si l'instant de la signature n'est pas
     * plausible, ou si le contenu reçu n'est plus celui que la signature a figé.
     *
     * @param expediteur compte de la session qui transmet la note
     * @param maintenant instant du serveur à la réception
     */
    public void exigerIntegre(String expediteur, Instant maintenant) {
        exigerLeSignataire(expediteur);
        exigerUnInstantPlausible(maintenant);
        if (!EmpreinteDuContenu.de(contenuCanonique()).equals(signature.empreinte())) {
            throw new RegleMetierViolee("refus.domaine.tournee.empreinte-de-la-note-differente",
                    "Le contenu reçu ne correspond pas à l'empreinte signée sur l'appareil : la note a été modifiée "
                            + "après sa signature.");
        }
    }

    private void exigerLeSignataire(String expediteur) {
        if (!signature.signataire().equals(expediteur)) {
            throw new RegleMetierViolee("refus.domaine.tournee.signataire-autre-que-l-expediteur",
                    "Cette note a été signée par {{signataire}} : seule cette personne peut la transmettre.",
                    ParametreDeRefus.texte("signataire", signature.signataire()));
        }
    }

    private void exigerUnInstantPlausible(Instant maintenant) {
        Instant signeeA = signature.signeeA();
        if (signeeA.isAfter(maintenant.plus(OperationDeTerrain.DERIVE_TOLEREE))) {
            throw new RegleMetierViolee("refus.domaine.tournee.signature-datee-dans-l-avenir",
                    "La signature est datée dans l'avenir : vérifiez l'heure de l'appareil.");
        }
        if (signeeA.isBefore(realiseeA.minus(OperationDeTerrain.DERIVE_TOLEREE))) {
            throw new RegleMetierViolee("refus.domaine.tournee.signature-anterieure-a-l-intervention",
                    "La note est signée avant l'intervention qu'elle documente : vérifiez l'heure de l'appareil.");
        }
    }
}
