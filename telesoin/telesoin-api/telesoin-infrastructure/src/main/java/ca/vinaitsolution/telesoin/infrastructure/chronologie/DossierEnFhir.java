package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import ca.vinaitsolution.telesoin.domain.chronologie.ComplementDElement;
import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.MentionDArchivage;
import ca.vinaitsolution.telesoin.domain.chronologie.ModificationDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.PieceDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueExclue;
import ca.vinaitsolution.telesoin.domain.chronologie.Signalement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.StdSerializer;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Le dossier exporté en <strong>FHIR R4</strong> (critères 3.8 et 22.2, ADR-0088) : un {@code Bundle} de type
 * {@code document}, produit avec Jackson sur des enregistrements typés — HAPI FHIR n'est pas une dépendance du
 * projet.
 *
 * <p><strong>Rien d'inventé</strong>. L'export ne tient que la vue de la chronologie (ADR-0042) : un titre, un
 * détail, un auteur, deux dates, des compléments. Chaque ressource ne porte donc que cela :
 * <ul>
 *   <li>{@code Patient} — identifiant au registre, nom, prénom, date de naissance (jamais le NAM);</li>
 *   <li>{@code Organization} — l'établissement, par son code au registre des établissements;</li>
 *   <li>{@code Condition}, {@code AllergyIntolerance}, {@code MedicationStatement} — problèmes de santé, allergies,
 *       médication : le libellé en texte libre ({@code code.text}), sans code SNOMED CT, CIM-10 ni DIN, que la vue
 *       ne porte pas; aucun statut clinique, que la vue ne porte pas non plus — sauf le statut obligatoire de
 *       {@code MedicationStatement}, dit {@code unknown};</li>
 *   <li>{@code DocumentReference} — toute autre rubrique : le texte de l'élément en pièce {@code text/plain};</li>
 *   <li>{@code DocumentReference} — chaque pièce jointe (ADR-0130) : son contenu en {@code attachment.data}, lu au
 *       moment de l'écrire, avec sa taille et son empreinte SHA-1 ({@code hash}, seul algorithme admis par R4); une
 *       pièce retirée est {@code entered-in-error}, sans contenu. Au paquet de l'établissement, qui porte déjà chaque
 *       fichier, {@code attachment.url} désigne le fichier du paquet au lieu de le copier;</li>
 *   <li>{@code Composition} — une section par rubrique, incluse ou exclue avec sa raison, l'historique des
 *       modifications en narratif, et les limites de l'export.</li>
 * </ul>
 *
 * <p><strong>Codes locaux</strong>. Les rubriques, les raisons d'exclusion, le type de document et les
 * identifiants des éléments sont des codes de Télésoin, placés dans {@code coding} sous un système propre à
 * l'établissement, {@code urn:telesoin:etablissement:<code>:…}, documenté par l'ADR-0088 — jamais présentés
 * comme SNOMED CT ou LOINC.
 *
 * <p><strong>Identifiants stables</strong>. Chaque {@code id} est un UUID dérivé du contenu (usager, rubrique,
 * identifiant dans la source) : le même dossier donne les mêmes octets, et un élément garde son identifiant
 * d'un export à l'autre. Les renvois internes sont des {@code urn:uuid:}, résolus par le {@code fullUrl} d'une
 * entrée du Bundle.
 */
final class DossierEnFhir {

    /** La section qui dit la conservation d'un paquet d'archive (ADR-0138), et son code local. */
    static final String TITRE_DE_LA_CONSERVATION = "Conservation de l'archive";
    static final String CODE_DE_LA_CONSERVATION = "CONSERVATION_DE_L_ARCHIVE";

    static final String RFC_3986 = "urn:ietf:rfc:3986";
    static final String REGISTRE_DES_ETABLISSEMENTS = "urn:telesoin:registre-des-etablissements";
    static final String TYPE_DE_DOCUMENT = "EXPORT_DU_DOSSIER";
    static final String TITRE = "Export du dossier de l'usager";
    static final String LIBELLE_DES_PIECES = "Pièces jointes";
    static final String FORMAT_D_ARCHIVAGE = "Format d'archivage de l'établissement non confirmé (question 3.8 : "
            + "PDF/A, FHIR ou CDA). Ce Bundle suit FHIR R4 (4.0.1) sans profil canadien ni québécois; ses codes "
            + "sont locaux, sous le système urn:telesoin:etablissement:<code>.";

    private static final String XHTML = "<div xmlns=\"http://www.w3.org/1999/xhtml\">";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults()
            .changeDefaultPropertyInclusion(inclusion ->
                    JsonInclude.Value.construct(JsonInclude.Include.NON_EMPTY, JsonInclude.Include.NON_EMPTY))
            .enable(SerializationFeature.INDENT_OUTPUT).build();

    /** Les rubriques qui ont une ressource FHIR propre; toute autre devient un {@code DocumentReference}. */
    private static final Map<RubriqueDuDossier, Correspondance> CORRESPONDANCES = new EnumMap<>(Map.of(
            RubriqueDuDossier.PROBLEME_DE_SANTE, DossierEnFhir::condition,
            RubriqueDuDossier.ALLERGIE, DossierEnFhir::allergie,
            RubriqueDuDossier.MEDICATION, DossierEnFhir::medication));

    /** Une ressource FHIR, telle que le Bundle la porte. */
    sealed interface Ressource permits Patient, Organization, Composition, Condition, AllergyIntolerance,
            MedicationStatement, DocumentReference {
    }

    record Codage(String system, String code, String display) {
    }

    record Concept(List<Codage> coding, String text) {
    }

    record Identifiant(String system, String value) {
    }

    record Renvoi(String reference, String display) {
    }

    record Note(String authorString, String time, String text) {
    }

    record Narratif(String status, String div) {
    }

    record Nom(String family, List<String> given) {
    }

    /** Un {@code Attachment} FHIR : le texte d'un élément, ou une pièce jointe. */
    sealed interface Attachment permits Piece, Joint {
    }

    record Piece(String contentType, String data, String title) implements Attachment {
    }

    /**
     * Une pièce jointe, écrite par {@link EcritureDuJoint} : son contenu n'est lu qu'au moment où le Bundle l'écrit,
     * pour qu'une pièce seulement soit en mémoire à la fois.
     *
     * @param url le fichier du paquet qui porte le contenu, s'il n'est pas joint; sinon {@code null}
     */
    @JsonSerialize(using = EcritureDuJoint.class)
    record Joint(PieceDuDossier piece, DossierExporte.PiecesJointes joint, String url) implements Attachment {
    }

    record Contenu(Attachment attachment) {
    }

    record Periode(String start) {
    }

    record Contexte(Periode period) {
    }

    record Patient(String resourceType, String id, List<Identifiant> identifier, List<Nom> name, String birthDate,
                   Renvoi managingOrganization) implements Ressource {
    }

    record Organization(String resourceType, String id, List<Identifiant> identifier) implements Ressource {
    }

    record Condition(String resourceType, String id, List<Identifiant> identifier, Concept code, Renvoi subject,
                     String onsetDateTime, String recordedDate, Renvoi recorder, List<Note> note)
            implements Ressource {
    }

    record AllergyIntolerance(String resourceType, String id, List<Identifiant> identifier, Concept code,
                              Renvoi patient, String recordedDate, Renvoi recorder, List<Note> note)
            implements Ressource {
    }

    record MedicationStatement(String resourceType, String id, List<Identifiant> identifier, String status,
                               Concept medicationCodeableConcept, Renvoi subject, String effectiveDateTime,
                               String dateAsserted, Renvoi informationSource, List<Note> note) implements Ressource {
    }

    record DocumentReference(String resourceType, String id, List<Identifiant> identifier, String status,
                             Concept type, List<Concept> category, Renvoi subject, String date, List<Renvoi> author,
                             String description, List<Contenu> content, Contexte context) implements Ressource {
    }

    record Section(String title, Concept code, Narratif text, List<Renvoi> entry, Concept emptyReason) {
    }

    record Composition(String resourceType, String id, Identifiant identifier, String status, Concept type,
                       Renvoi subject, String date, List<Renvoi> author, String title, Renvoi custodian,
                       List<Section> section) implements Ressource {
    }

    record Entree(String fullUrl, Ressource resource) {
    }

    record Bundle(String resourceType, String id, Identifiant identifier, String type, String timestamp,
                  List<Entree> entry) {
    }

    /** Ce qui fait d'un élément de la chronologie une ressource : son identifiant, et l'usager auquel il renvoie. */
    @FunctionalInterface
    private interface Correspondance {
        Ressource ressource(ElementDeChronologie element, Lieu lieu);
    }

    /**
     * Le cadre d'un élément dans le Bundle : son {@code id}, l'usager et les systèmes de codes de l'établissement.
     */
    private record Lieu(String id, Renvoi usager, Systemes systemes) {
    }

    /** Les systèmes de codes locaux, propres à l'établissement qui exporte (ADR-0088). */
    record Systemes(String prefixe) {

        static Systemes de(IdentifiantEtablissement etablissement) {
            return new Systemes("urn:telesoin:etablissement:" + etablissement.code());
        }

        String usager() {
            return prefixe + ":usager";
        }

        String rubrique() {
            return prefixe + ":rubrique-du-dossier";
        }

        String raison() {
            return prefixe + ":raison-d-exclusion";
        }

        String typeDeDocument() {
            return prefixe + ":type-de-document";
        }

        String element(RubriqueDuDossier rubrique) {
            return prefixe + ":element:" + rubrique.name().toLowerCase(Locale.ROOT).replace('_', '-');
        }

        String pieceJointe() {
            return prefixe + ":piece-jointe";
        }
    }

    private DossierEnFhir() {
    }

    static byte[] octets(DossierExporte dossier) {
        return json(bundle(dossier));
    }

    /** Le Bundle écrit en flux : les pièces jointes y passent une à une (ADR-0130). */
    static void ecrire(DossierExporte dossier, OutputStream sortie) throws IOException {
        JSON.writeValue(sortie, bundle(dossier));
    }

    static Bundle bundle(DossierExporte dossier) {
        DossierExporte.EnTete entete = dossier.entete();
        Systemes systemes = Systemes.de(entete.etablissement());
        String usager = entete.usager().identifiant().valeur().toString();
        String patient = "urn:uuid:" + usager;
        String organisation = urn("etablissement:" + entete.etablissement().code());
        String composition = urn("composition:" + usager + ":" + entete.produitLe().toInstant());
        String bundle = urn("bundle:" + usager + ":" + entete.produitLe().toInstant());

        List<Entree> elements = new ArrayList<>();
        List<Section> sections = new ArrayList<>();
        for (DossierExporte.RubriqueExportee rubrique : dossier.incluses()) {
            List<Entree> entrees = rubrique.elements().stream()
                    .map(element -> entree(element, usager, systemes)).toList();
            elements.addAll(entrees);
            sections.add(incluse(rubrique, entrees, systemes));
        }
        dossier.piecesJointes().ifPresent(joint -> {
            List<Entree> pieces = joint.pieces().stream().map(piece -> piece(piece, joint, usager, systemes))
                    .toList();
            elements.addAll(pieces);
            sections.add(pieces(joint, pieces, systemes));
        });
        dossier.exclues().forEach(exclue -> sections.add(exclue(exclue, systemes)));
        sections.add(limites());
        dossier.archivage().ifPresent(mention -> sections.add(conservation(mention, systemes)));

        List<Entree> entrees = new ArrayList<>();
        entrees.add(new Entree(composition, new Composition("Composition", id(composition),
                new Identifiant(RFC_3986, composition), "final",
                concept(systemes.typeDeDocument(), TYPE_DE_DOCUMENT, TITRE), new Renvoi(patient, null),
                horodatage(entete), List.of(new Renvoi(null, entete.auteur())), TITRE,
                new Renvoi(organisation, null), sections)));
        entrees.add(new Entree(patient, new Patient("Patient", usager,
                List.of(new Identifiant(systemes.usager(), usager)),
                List.of(new Nom(entete.usager().nom(), List.of(entete.usager().prenom()))),
                entete.usager().dateDeNaissance().toString(), new Renvoi(organisation, null))));
        entrees.add(new Entree(organisation, new Organization("Organization", id(organisation),
                List.of(new Identifiant(REGISTRE_DES_ETABLISSEMENTS, entete.etablissement().code())))));
        entrees.addAll(elements);
        return new Bundle("Bundle", id(bundle), new Identifiant(RFC_3986, bundle), "document", horodatage(entete),
                entrees);
    }

    /** Le fichier du Bundle : {@code dossier-<identifiant au registre>-<jour>.fhir.json}, sans nom ni NAM. */
    static String nomDeFichier(DossierExporte dossier) {
        return "dossier-%s-%s.fhir.json".formatted(dossier.entete().usager().identifiant().valeur(),
                dossier.entete().produitLe().toLocalDate());
    }

    private static Entree entree(ElementDeChronologie element, String usager, Systemes systemes) {
        String fullUrl = urn("element:" + usager + ":" + element.reference().cle());
        Lieu lieu = new Lieu(id(fullUrl), new Renvoi("urn:uuid:" + usager, null), systemes);
        return new Entree(fullUrl, CORRESPONDANCES.getOrDefault(element.rubrique(), DossierEnFhir::document)
                .ressource(element, lieu));
    }

    private static Ressource condition(ElementDeChronologie element, Lieu lieu) {
        ElementDeChronologie.Imputation imputation = element.imputation();
        return new Condition("Condition", lieu.id(), identifiants(element, lieu), texte(element), lieu.usager(),
                instant(imputation.effetA()), instant(imputation.consigneA()), auteur(imputation.auteur()),
                notes(element));
    }

    /** La date d'effet n'est pas une date d'apparition : la source des allergies y met la date de consignation. */
    private static Ressource allergie(ElementDeChronologie element, Lieu lieu) {
        ElementDeChronologie.Imputation imputation = element.imputation();
        return new AllergyIntolerance("AllergyIntolerance", lieu.id(), identifiants(element, lieu), texte(element),
                lieu.usager(), instant(imputation.consigneA()), auteur(imputation.auteur()), notes(element));
    }

    /** {@code status} est obligatoire en FHIR R4 et la vue ne le porte pas : {@code unknown}, valeur du jeu R4. */
    private static Ressource medication(ElementDeChronologie element, Lieu lieu) {
        ElementDeChronologie.Imputation imputation = element.imputation();
        return new MedicationStatement("MedicationStatement", lieu.id(), identifiants(element, lieu), "unknown",
                texte(element), lieu.usager(), instant(imputation.effetA()), instant(imputation.consigneA()),
                auteur(imputation.auteur()), notes(element));
    }

    private static Ressource document(ElementDeChronologie element, Lieu lieu) {
        ElementDeChronologie.Imputation imputation = element.imputation();
        RubriqueDuDossier rubrique = element.rubrique();
        StringBuilder texte = new StringBuilder(element.contenu().titre());
        notes(element).forEach(note -> texte.append('\n').append(ligne(note)));
        Piece piece = new Piece("text/plain; charset=utf-8",
                Base64.getEncoder().encodeToString(texte.toString().getBytes(StandardCharsets.UTF_8)),
                element.contenu().titre());
        Renvoi auteur = auteur(imputation.auteur());
        return new DocumentReference("DocumentReference", lieu.id(), identifiants(element, lieu), "current",
                concept(lieu.systemes().rubrique(), rubrique.name(), rubrique.libelle()), List.of(), lieu.usager(),
                instant(imputation.consigneA()), auteur == null ? List.of() : List.of(auteur),
                element.contenu().titre(), List.of(new Contenu(piece)),
                new Contexte(new Periode(instant(imputation.effetA()))));
    }

    /**
     * Une pièce jointe : {@code current} et son contenu, ou {@code entered-in-error} et rien d'autre que sa description
     * et le motif du retrait. Au paquet, le contenu est désigné par le fichier qui le porte (ADR-0130).
     */
    private static Entree piece(PieceDuDossier piece, DossierExporte.PiecesJointes joint, String usager,
                                Systemes systemes) {
        String fullUrl = urn("piece-jointe:" + usager + ":" + piece.identifiant());
        String description = piece.retrait().map(retrait -> piece.description().titre() + " — retirée du dossier le "
                + instant(retrait.le()) + " par " + retrait.par() + " : " + retrait.motif())
                .orElse(piece.description().titre());
        String url = joint.contenusJoints() ? null
                : "pieces-jointes/" + usager + "/" + piece.identifiant() + "-" + piece.fichier().nom();
        return new Entree(fullUrl, new DocumentReference("DocumentReference", id(fullUrl),
                List.of(new Identifiant(systemes.pieceJointe(), piece.identifiant().toString())),
                piece.estRetiree() ? "entered-in-error" : "current",
                concept(systemes.rubrique(), RubriqueExclue.CODE_PIECES_JOINTES, LIBELLE_DES_PIECES),
                List.of(new Concept(List.of(), piece.description().categorie())), new Renvoi("urn:uuid:" + usager, null),
                instant(piece.depot().le()), List.of(new Renvoi(null, piece.depot().par())), description,
                List.of(new Contenu(new Joint(piece, joint, url))), null));
    }

    private static Section pieces(DossierExporte.PiecesJointes joint, List<Entree> entrees, Systemes systemes) {
        StringBuilder div = new StringBuilder(XHTML);
        if (joint.pieces().isEmpty()) {
            div.append("<p>Aucune pièce jointe au dossier.</p>");
        } else {
            div.append("<ul>");
            joint.pieces().forEach(piece -> div.append("<li>").append(echapper(instant(piece.depot().le()) + " — "
                    + piece.description().titre() + " (" + piece.fichier().nom() + ")"
                    + (piece.estRetiree() ? " — retirée, contenu non livré" : ""))).append("</li>"));
            div.append("</ul>");
        }
        return new Section(LIBELLE_DES_PIECES, concept(systemes.rubrique(), RubriqueExclue.CODE_PIECES_JOINTES,
                LIBELLE_DES_PIECES), new Narratif("generated", div.append("</div>").toString()),
                entrees.stream().map(entree -> new Renvoi(entree.fullUrl(), null)).toList(), null);
    }

    private static List<Identifiant> identifiants(ElementDeChronologie element, Lieu lieu) {
        return List.of(new Identifiant(lieu.systemes().element(element.rubrique()),
                element.reference().identifiant()));
    }

    private static Concept texte(ElementDeChronologie element) {
        return new Concept(List.of(), element.contenu().titre());
    }

    /** Le détail, les signalements, les compléments et le lien de l'élément, dans cet ordre. */
    private static List<Note> notes(ElementDeChronologie element) {
        List<Note> notes = new ArrayList<>();
        if (element.contenu().detail() != null) {
            notes.add(new Note(null, null, element.contenu().detail()));
        }
        for (Signalement signalement : element.annotations().signalements()) {
            notes.add(new Note(null, null, "Signalement : " + signalement.libelle()));
        }
        for (ComplementDElement complement : element.annotations().complements()) {
            notes.add(new Note(complement.auteur(), instant(complement.consigneA()),
                    complement.nature() + " : " + complement.texte()));
        }
        element.annotations().lieA().ifPresent(lie ->
                notes.add(new Note(null, null, "Lié à l'élément " + lie + " de la même rubrique")));
        return notes;
    }

    private static String ligne(Note note) {
        if (note.time() == null) {
            return note.text();
        }
        String auteur = note.authorString() == null ? "" : note.authorString() + ", ";
        return "%s (%s%s)".formatted(note.text(), auteur, note.time());
    }

    private static Section incluse(DossierExporte.RubriqueExportee rubrique, List<Entree> entrees,
                                   Systemes systemes) {
        RubriqueDuDossier code = rubrique.rubrique();
        StringBuilder div = new StringBuilder(XHTML);
        if (rubrique.elements().isEmpty()) {
            div.append("<p>Aucun élément au dossier.</p>");
        } else {
            div.append("<ul>");
            rubrique.elements().forEach(element -> div.append("<li>").append(echapper(
                    instant(element.effetA()) + " — " + element.contenu().titre())).append("</li>"));
            div.append("</ul>");
        }
        if (!rubrique.modifications().isEmpty()) {
            div.append("<p>Historique des modifications :</p><ul>");
            rubrique.modifications().forEach(modification -> div.append("<li>").append(echapper(
                    modification(modification))).append("</li>"));
            div.append("</ul>");
        }
        return new Section(code.libelle(), concept(systemes.rubrique(), code.name(), code.libelle()),
                new Narratif("generated", div.append("</div>").toString()),
                entrees.stream().map(entree -> new Renvoi(entree.fullUrl(), null)).toList(), null);
    }

    private static String modification(ModificationDuDossier modification) {
        String changements = modification.description().changements().isEmpty() ? ""
                : " : " + String.join("; ", modification.description().changements());
        return "%s — %s — %s%s".formatted(instant(modification.consigneeA()), modification.auteur(),
                modification.description().objet(), changements);
    }

    private static Section exclue(RubriqueExclue exclue, Systemes systemes) {
        String div = XHTML + "<p>" + echapper("Rubrique exclue de l'export. " + exclue.raison().libelle())
                + "</p></div>";
        return new Section(exclue.libelle(), concept(systemes.rubrique(), exclue.code(), exclue.libelle()),
                new Narratif("generated", div), List.of(),
                concept(systemes.raison(), exclue.raison().name(), exclue.raison().libelle()));
    }

    /** La durée et le lieu de conservation d'un paquet d'archive (ADR-0138), en narratif. */
    private static Section conservation(MentionDArchivage mention, Systemes systemes) {
        return new Section(TITRE_DE_LA_CONSERVATION, concept(systemes.rubrique(), CODE_DE_LA_CONSERVATION,
                TITRE_DE_LA_CONSERVATION), new Narratif("generated", narratifDeLaConservation(mention)), List.of(),
                null);
    }

    /** Le narratif XHTML de la section de conservation, tel que la composition le porte. */
    static String narratifDeLaConservation(MentionDArchivage mention) {
        return XHTML + "<p>" + echapper(mention.enClair()) + "</p></div>";
    }

    private static Section limites() {
        StringBuilder div = new StringBuilder(XHTML).append("<ul>");
        Stream.concat(Stream.of(FORMAT_D_ARCHIVAGE), DossierEnJson.LIMITES.stream())
                .forEach(limite -> div.append("<li>").append(echapper(limite)).append("</li>"));
        return new Section("Limites de l'export", null, new Narratif("generated", div.append("</ul></div>")
                .toString()), List.of(), null);
    }

    private static Concept concept(String systeme, String code, String libelle) {
        return new Concept(List.of(new Codage(systeme, code, libelle)), libelle);
    }

    private static Renvoi auteur(String auteur) {
        return auteur == null ? null : new Renvoi(null, auteur);
    }

    /** Un instant FHIR exige les secondes : le format ISO à décalage les écrit toujours. */
    private static String horodatage(DossierExporte.EnTete entete) {
        return entete.produitLe().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    private static String instant(Instant instant) {
        return instant.toString();
    }

    private static String urn(String graine) {
        return "urn:uuid:" + UUID.nameUUIDFromBytes(graine.getBytes(StandardCharsets.UTF_8));
    }

    private static String id(String urn) {
        return urn.substring("urn:uuid:".length());
    }

    /** Le narratif est du XHTML : le texte saisi y entre échappé, jamais comme balisage. */
    static String echapper(String texte) {
        return texte.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /**
     * Écrit l'{@code Attachment} d'une pièce jointe : son contenu n'est lu qu'ici, au moment de l'écrire, puis oublié.
     * {@code hash} est le SHA-1 du contenu, en Base64 — le seul algorithme que R4 admet pour ce champ; l'empreinte
     * SHA-256 de l'établissement reste au manifeste de l'archive et dans la description de la pièce au dossier.
     */
    static final class EcritureDuJoint extends StdSerializer<Joint> {

        EcritureDuJoint() {
            super(Joint.class);
        }

        @Override
        public void serialize(Joint joint, JsonGenerator sortie, SerializationContext fournisseur) {
            PieceDuDossier.Fichier fichier = joint.piece().fichier();
            sortie.writeStartObject();
            sortie.writeStringProperty("contentType", fichier.typeDuContenu());
            if (joint.joint().contenusJoints() && joint.piece().contenuExporte()) {
                byte[] contenu = joint.joint().contenu(joint.piece());
                sortie.writeBinaryProperty("data", contenu);
                sortie.writeStringProperty("hash", Base64.getEncoder().encodeToString(
                        PaquetDuDossierZip.condensat("SHA-1").digest(contenu)));
            }
            if (joint.url() != null) {
                sortie.writeStringProperty("url", joint.url());
            }
            sortie.writeNumberProperty("size", fichier.taille());
            sortie.writeStringProperty("title", fichier.nom());
            sortie.writeStringProperty("creation", instant(joint.piece().depot().le()));
            sortie.writeEndObject();
        }
    }

    /* Visible des essais : le rattrapage imposé par Jackson y devient atteignable. */
    static byte[] json(Object contenu) {
        try {
            return JSON.writeValueAsBytes(contenu);
        } catch (JacksonException echec) {
            throw new IllegalStateException("Bundle FHIR du dossier impossible à écrire.", echec);
        }
    }
}
