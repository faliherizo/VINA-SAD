package ca.vinaitsolution.telesoin.domain.interfacage;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Le message HL7 v2 MDM qui verse une note d'intervention au DCI (critère 19.10, ADR-0066) : T02 pour une note nouvelle,
 * T10 pour une rectification, qui nomme en TXA-13 la note remplacée. L'usager est désigné par son NAM (PID-3, autorité
 * RAMQ), suivi de la visite minimale (PV1) que la structure MDM_T02 exige; la note voyage en OBX de type TX, échappée.
 * Le document est dit authentifié (TXA-17 = AU) : une note consignée ne se modifie plus que par rectification.
 */
public final class DocumentMdm {

    /** L'application destinataire, au MSH-5. */
    public static final String DESTINATAIRE = "DCI";
    private static final Delimiteurs D = Delimiteurs.NORMAUX;
    private static final DateTimeFormatter JOUR = DateTimeFormatter.BASIC_ISO_DATE;
    /**
     * La visite minimale que la structure MDM_T02 exige entre PID et TXA (HL7 v2.5, ADR-0152) : une intervention à
     * domicile est une prestation externe (PV1-2 = O, table 0004), sans séjour hospitalier à désigner.
     */
    private static final String PV1 = "PV1|1|O";

    private DocumentMdm() {
    }

    /** Le message, ses segments séparés par un retour de chariot. */
    public static String composer(NoteATransmettre note, String etablissement, Instant maintenant, ZoneId fuseau) {
        String evenement = note.rectifiee().isPresent() ? "T10" : "T02";
        String horodatage = HorodatageHl7.ecrire(maintenant, fuseau);
        String realisee = HorodatageHl7.ecrire(note.realiseeA(), fuseau);
        String msh = String.join("|", "MSH", D.encodage(), "TELESOIN", D.echapper(etablissement), DESTINATAIRE, "",
                horodatage, "", "MDM^" + evenement + "^MDM_T02", note.note().toString(), "P", "2.5");
        String evn = String.join("|", "EVN", evenement, horodatage);
        String pid = String.join("|", "PID", "1", "", note.nam().valeur() + "^^^RAMQ^JHN", "",
                D.echapper(note.nom()) + "^" + D.echapper(note.prenom()), "", JOUR.format(note.naissance()));
        String txa = String.join("|", "TXA", "1", D.echapper(note.type()), "TX", realisee, D.echapper(note.auteur()),
                "", "", "", "", "", "", note.note().toString(), note.rectifiee().map(Object::toString).orElse(""), "",
                "", "", "AU");
        String obx = String.join("|", "OBX", "1", "TX", D.echapper(note.type()) + "^Note d'intervention", "",
                D.echapper(note.resume()), "", "", "", "", "", "F", "", "", realisee);
        String nte = String.join("|", "NTE", "1", "", "Durée : " + note.dureeMinutes() + " min");
        return String.join("\r", msh, evn, pid, PV1, txa, obx, nte) + "\r";
    }
}
