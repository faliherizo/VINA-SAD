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
 * <p>Signée sur place dans une session du fournisseur (ADR-0209), elle n'a pas de tracé : elle nomme l'enveloppe du
 * fournisseur, dont le journal atteste le signataire, sa qualité et le professionnel présent.
 *
 * @param nom          le nom du signataire, tel qu'il l'a dit ou tapé
 * @param recapitulatif le texte canonique signé, qui cite l'empreinte du tracé
 * @param enveloppe    l'enveloppe du fournisseur, quand l'usager a signé dans sa session sur place
 */
public record SignatureDeLUsager(String nom, QualiteDuSignataire qualite, Optional<TraceManuscrite> trace,
                                 String recapitulatif, SceauDeLaPreuve sceau, Optional<String> enveloppe)
        implements PreuveDeConfirmation {

    static final int NOM_MAXIMAL = 200;
    static final int ENVELOPPE_MAXIMALE = 100;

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
        enveloppe = Objects.requireNonNullElse(enveloppe, Optional.<String>empty());
        exigerUneEnveloppeSansTrace(enveloppe, trace);
    }

    /** Une signature tracée ou tapée sur l'appareil : sans enveloppe du fournisseur. */
    public SignatureDeLUsager(String nom, QualiteDuSignataire qualite, Optional<TraceManuscrite> trace,
                              String recapitulatif, SceauDeLaPreuve sceau) {
        this(nom, qualite, trace, recapitulatif, sceau, Optional.empty());
    }

    /**
     * La signature tout juste recueillie : le sceau doit porter sur ce récapitulatif. Relue de la base, elle se
     * reconstitue telle quelle, et {@link #estIntegre()} dit si elle a été altérée depuis.
     */
    public static SignatureDeLUsager recueillie(String nom, QualiteDuSignataire qualite,
                                                Optional<TraceManuscrite> trace, String recapitulatif,
                                                SceauDeLaPreuve sceau) {
        return integre(new SignatureDeLUsager(nom, qualite, trace, recapitulatif, sceau));
    }

    /**
     * La signature tout juste faite sur place dans la session du fournisseur (ADR-0209) : son sceau, relu chez lui,
     * doit porter sur ce récapitulatif.
     */
    public static SignatureDeLUsager signeeSurPlace(String nom, QualiteDuSignataire qualite, String recapitulatif,
                                                    SceauDeLaPreuve sceau, String enveloppe) {
        return integre(new SignatureDeLUsager(nom, qualite, Optional.empty(), recapitulatif, sceau,
                Optional.ofNullable(enveloppe)));
    }

    private static SignatureDeLUsager integre(SignatureDeLUsager signature) {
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
        return recapituler(service, nom, qualite, trace.map(tracee -> "tracé manuscrit, empreinte SHA-256 "
                + tracee.empreinte()).orElse("nom tapé par le signataire"));
    }

    /**
     * Le texte canonique que signe sur place, dans la session du fournisseur, l'usager ou son représentant (ADR-0209) :
     * le même service, puis le signataire et le fournisseur qui recueille sa signature. Le texte est connu avant que
     * l'enveloppe n'existe : c'est son empreinte que l'enveloppe fait signer.
     */
    public static String recapitulerSurPlace(String service, String nom, QualiteDuSignataire qualite,
                                             String fournisseur) {
        return recapituler(service, nom, qualite, "en personne, sur l'appareil de l'intervenant, dans une session de "
                + fournisseur);
    }

    private static String recapituler(String service, String nom, QualiteDuSignataire qualite, String signe) {
        if (service == null || service.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.recapitulatif-service-signer-vide",
                    "Le récapitulatif du service à signer est vide.");
        }
        return service.strip() + "\nSignataire : " + exigerLeNom(nom) + " (" + qualite.enClair() + ")\nSignature : "
                + signe;
    }

    private static void exigerUneEnveloppeSansTrace(Optional<String> enveloppe, Optional<TraceManuscrite> trace) {
        if (enveloppe.isPresent() && (trace.isPresent() || enveloppe.get().isBlank()
                || enveloppe.get().length() > ENVELOPPE_MAXIMALE)) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.signature-sur-place-nomme-son-enveloppe",
                    "Une signature faite sur place nomme l'enveloppe du fournisseur, sans tracé.");
        }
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
