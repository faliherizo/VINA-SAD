package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Objects;
import java.util.Optional;

/**
 * La preuve d'une confirmation signée par l'usager, ou son représentant (critère 7.6, ADR-0103) : qui a signé, son
 * tracé manuscrit — absent quand il a tapé son nom, faute de pouvoir tracer —, le récapitulatif du service qu'il a
 * signé, et le sceau que le fournisseur de signature électronique a apposé sur l'empreinte de ce récapitulatif. Seule
 * l'empreinte est partie chez le fournisseur : ni le récapitulatif ni le tracé.
 *
 * @param nom          le nom du signataire, tel qu'il l'a dit ou tapé
 * @param recapitulatif le texte canonique signé, qui cite l'empreinte du tracé
 */
public record SignatureDeLUsager(String nom, QualiteDuSignataire qualite, Optional<TraceManuscrite> trace,
                                 String recapitulatif, SceauDeLaPreuve sceau) implements PreuveDeConfirmation {

    static final int NOM_MAXIMAL = 200;

    public SignatureDeLUsager {
        nom = exigerLeNom(nom);
        if (qualite == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.dites-signe-usager-son-representant",
                    "Dites qui signe : l'usager, ou son représentant.");
        }
        trace = Objects.requireNonNullElse(trace, Optional.<TraceManuscrite>empty());
        if (recapitulatif == null || recapitulatif.isBlank() || sceau == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.signature-usager-porte-recapitulatif-signe-son",
                    "Une signature de l'usager porte le récapitulatif signé et son sceau.");
        }
    }

    /**
     * La signature tout juste recueillie : le sceau doit porter sur ce récapitulatif. Relue de la base, elle se
     * reconstitue telle quelle, et {@link #estIntegre()} dit si elle a été altérée depuis.
     */
    public static SignatureDeLUsager recueillie(String nom, QualiteDuSignataire qualite,
                                                Optional<TraceManuscrite> trace, String recapitulatif,
                                                SceauDeLaPreuve sceau) {
        SignatureDeLUsager signature = new SignatureDeLUsager(nom, qualite, trace, recapitulatif, sceau);
        if (!signature.estIntegre()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.sceau-porte-recapitulatif-signe",
                    "Le sceau ne porte pas sur le récapitulatif signé.");
        }
        return signature;
    }

    /**
     * Le texte canonique que signe l'usager : les lignes du service confirmé, puis le signataire et la façon dont il a
     * signé — l'empreinte du tracé y figure, si bien que le sceau lie aussi le tracé.
     */
    public static String recapituler(String service, String nom, QualiteDuSignataire qualite,
                                     Optional<TraceManuscrite> trace) {
        if (service == null || service.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.recapitulatif-service-signer-vide",
                    "Le récapitulatif du service à signer est vide.");
        }
        String signe = trace.map(tracee -> "tracé manuscrit, empreinte SHA-256 " + tracee.empreinte())
                .orElse("nom tapé par le signataire");
        return service.strip() + "\nSignataire : " + exigerLeNom(nom) + " (" + qualite.enClair() + ")\nSignature : "
                + signe;
    }

    /** Vrai si le récapitulatif relu a encore l'empreinte que le sceau atteste. */
    public boolean estIntegre() {
        return sceau.porteSur(recapitulatif);
    }

    @Override
    public ModeDeConfirmation mode() {
        return ModeDeConfirmation.SIGNATURE_DE_L_USAGER;
    }

    private static String exigerLeNom(String nom) {
        String nettoye = nom == null ? "" : nom.strip();
        if (nettoye.isEmpty() || nettoye.length() > NOM_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.nom-signataire-obligatoire-caracteres-plus",
                    "Le nom du signataire est obligatoire, en {{nomMaximal}} caractères au plus.",
                    ParametreDeRefus.texte("nomMaximal", String.valueOf(NOM_MAXIMAL)));
        }
        return nettoye;
    }
}
