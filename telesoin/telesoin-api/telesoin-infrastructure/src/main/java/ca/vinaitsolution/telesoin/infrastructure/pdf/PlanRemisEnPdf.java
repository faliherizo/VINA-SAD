package ca.vinaitsolution.telesoin.infrastructure.pdf;

import ca.vinaitsolution.telesoin.application.plan.PlanARemettre;
import ca.vinaitsolution.telesoin.application.plan.RedactionDuPlanRemis;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueElement;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueResponsable;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.BaseFont;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.temporal.TemporalAccessor;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Le plan remis à l'usager, en PDF/A-2b (addenda 1, Q19; ADR-0179) : un document qui se lit à l'écran et s'imprime tel
 * quel, écrit par {@link DocumentPdfA} comme le document lisible du dossier (ADR-0099).
 *
 * <p>Les libellés qui entourent le plan sont lus dans {@code i18n/libelles*.properties} ({@code document.plan-remis.*}),
 * dans la langue de la remise; une clé que cette langue ne rédige pas retombe sur le français. Les textes saisis par
 * les intervenants — problématiques, objectifs, moyens, résultats — sont remis tels qu'ils ont été écrits.
 */
public final class PlanRemisEnPdf implements RedactionDuPlanRemis {

    static final String TYPE_DE_CONTENU = "application/pdf";
    private static final String PREFIXE = "document.plan-remis.";

    private final TraductionDesLibelles traduction;
    private final Set<LangueDeLibelle> langues;

    /** @param offertes les langues du catalogue (ADR-0087); seules celles où le document est rédigé sont gardées */
    public PlanRemisEnPdf(TraductionDesLibelles traduction, Collection<LangueDeLibelle> offertes) {
        this.traduction = traduction;
        this.langues = offertes.stream()
                .filter(langue -> traduction.traduire(PREFIXE + "titre", langue).isPresent())
                .collect(Collectors.toCollection(TreeSet::new));
    }

    @Override
    public Set<LangueDeLibelle> langues() {
        return Set.copyOf(langues);
    }

    @Override
    public Document rediger(PlanARemettre plan) {
        return new Document(new Redaction(plan).rendre(), TYPE_DE_CONTENU);
    }

    /** Une rédaction : le plan, sa langue, ses formats de date, et le document en cours d'écriture. */
    private final class Redaction {

        private final PlanARemettre plan;
        private final LangueDeLibelle langue;
        private final DateTimeFormatter jour;
        private final DateTimeFormatter instant;
        private final com.lowagie.text.Document document = new com.lowagie.text.Document(PageSize.LETTER, 54, 54,
                54, 54);
        private final Font titre;
        private final Font intertitre;
        private final Font texte;

        Redaction(PlanARemettre plan) {
            this.plan = plan;
            this.langue = plan.remise().langue();
            Locale locale = Locale.forLanguageTag(langue.code() + "-CA");
            this.jour = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale);
            this.instant = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.LONG, FormatStyle.SHORT)
                    .withLocale(locale);
            BaseFont police = DocumentPdfA.police();
            this.titre = new Font(police, 16);
            this.intertitre = new Font(police, 12, Font.BOLD);
            this.texte = new Font(police, 10.5f);
        }

        /** Le document écrit en mémoire : seul le profil sRGB, s'il était illisible, ferait échouer l'écriture. */
        byte[] rendre() {
            ByteArrayOutputStream octets = new ByteArrayOutputStream();
            try {
                DocumentPdfA.ouvrir(document, octets, new DocumentPdfA.Identification(libelle("titre", Map.of()),
                        plan.remise().par(), plan.remise().le()));
            } catch (IOException erreur) {
                throw new UncheckedIOException("Le plan remis n'a pu être écrit.", erreur);
            }
            entete();
            elements();
            pied();
            document.close();
            return octets.toByteArray();
        }

        private void entete() {
            PlanARemettre.Destinataire destinataire = plan.destinataire();
            ajouter(libelle("titre", Map.of()), titre, 0);
            ajouter(plan.designation().type() + " — " + plan.designation().titre(), intertitre, 10);
            ajouter(libelle("destinataire", Map.of("prenom", destinataire.prenom(), "nom", destinataire.nom(),
                    "naissance", date(destinataire.dateDeNaissance()))), texte, 6);
            ajouter(libelle("etablissement", Map.of("etablissement", plan.designation().etablissement())), texte, 0);
            ajouter(libelle("version", Map.of("numero", String.valueOf(plan.version().resume().numero()),
                    "date", date(plan.version().resume().enVigueurLe()))), texte, 6);
            ajouter(libelle("situation." + plan.situation().name(), Map.of()), intertitre, 2);
            if (plan.version().resume().motif() != null) {
                ajouter(libelle("motif", Map.of("motif", plan.version().resume().motif())), texte, 2);
            }
        }

        private void elements() {
            ajouter(libelle("elements", Map.of()), intertitre, 16);
            if (plan.version().elements().isEmpty()) {
                ajouter(libelle("aucun-element", Map.of()), texte, 4);
                return;
            }
            int numero = 1;
            for (VueElement element : plan.version().elements()) {
                element(numero++, element);
            }
        }

        private void element(int numero, VueElement element) {
            ajouter(libelle("element", Map.of("numero", String.valueOf(numero))), intertitre, 10);
            texte("problematique", element.intention().problematique());
            texte("objectif", element.intention().objectif());
            texte("moyens", element.intention().moyens());
            texte("responsables", element.responsables().stream().map(VueResponsable::libelle)
                    .collect(Collectors.joining(", ")));
            if (element.suivi().echeance() != null) {
                ajouter(libelle("echeance", Map.of("date", date(element.suivi().echeance()))), texte, 0);
            }
            texte("resultat-attendu", element.suivi().resultatAttendu());
            texte("resultat-atteint", element.suivi().resultatAtteint());
            ajouter(libelle("etat", Map.of("etat", libelle("etat." + element.suivi().etat(), Map.of()))), texte, 0);
            texte("motif-de-cessation", element.suivi().motifDeCessation());
        }

        private void pied() {
            ajouter(libelle("remis-le", Map.of("instant", instant.format(plan.remise().le()), "fuseau",
                    plan.remise().le().getZone().getId(), "par", plan.remise().par())), texte, 18);
            ajouter(libelle("pied", Map.of()), texte, 4);
        }

        /** Un texte saisi, précédé de son libellé; absent ou vide, la ligne n'est pas écrite. */
        private void texte(String cle, String saisi) {
            if (saisi != null && !saisi.isBlank()) {
                ajouter(libelle(cle, Map.of("texte", saisi)), texte, 0);
            }
        }

        private String date(TemporalAccessor jourCivil) {
            return jour.format(jourCivil);
        }

        private String libelle(String cle, Map<String, String> valeurs) {
            String gabarit = traduction.traduire(PREFIXE + cle, langue)
                    .or(() -> traduction.traduire(PREFIXE + cle))
                    .orElseThrow(() -> new IllegalStateException("Libellé non livré : " + PREFIXE + cle));
            for (Map.Entry<String, String> valeur : valeurs.entrySet()) {
                gabarit = gabarit.replace("{{" + valeur.getKey() + "}}", valeur.getValue());
            }
            return gabarit;
        }

        private void ajouter(String contenu, Font police, float espaceAvant) {
            Paragraph paragraphe = new Paragraph(contenu, police);
            paragraphe.setSpacingBefore(espaceAvant);
            document.add(paragraphe);
        }
    }
}
