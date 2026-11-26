package ca.vinaitsolution.telesoin.application.bdd.chronologie;

import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.MAINTENANT;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.chronologie.DossierProduit;
import ca.vinaitsolution.telesoin.application.chronologie.ExporterLeDossier;
import ca.vinaitsolution.telesoin.application.doubles.DossierChronologiqueDEssai;
import ca.vinaitsolution.telesoin.application.piecejointe.JoindreAuDossier;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.PieceDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RaisonDExclusion;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueExclue;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDesPiecesJointes;
import ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation;
import ca.vinaitsolution.telesoin.domain.interpretation.Observation;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.piecejointe.CategorieDePieceJointe;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Export complet du dossier, sans plafond et avec ses pièces jointes » (US-507, CE-01 à CE-05), sur le
 * banc {@link DossierChronologiqueDEssai} et la vraie source des pièces jointes; le producteur retient le dossier et
 * lit chaque contenu livré, comme l'archive le ferait.
 */
public class EtapesDeLExportComplet {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F'};
    private static final byte[] PDF = "%PDF-1.7\nRésumé de sortie".getBytes(StandardCharsets.UTF_8);

    private DossierChronologiqueDEssai essai;
    private ExporterLeDossier export;
    private DossierExporte produit;
    private DossierProduit resultat;
    private final Map<String, byte[]> livres = new HashMap<>();
    private final List<String> lus = new ArrayList<>();
    private final Map<String, UUID> deposees = new HashMap<>();

    @Etantdonné("le dossier complet à exporter de Rita Tremblay")
    public void dossier() {
        essai = new DossierChronologiqueDEssai();
        SourceDesPiecesJointes vraie = essai.sourceDesPieces();
        essai.piecesJointes.add(new SourceDesPiecesJointes() {
            @Override
            public CleDeModule module() {
                return vraie.module();
            }

            @Override
            public boolean estLisible(ContexteAutorisation contexte, IdentifiantUsager usager) {
                return vraie.estLisible(contexte, usager);
            }

            @Override
            public List<PieceDuDossier> pieces(ContexteAutorisation contexte, IdentifiantUsager usager) {
                return vraie.pieces(contexte, usager);
            }

            @Override
            public byte[] contenu(ContexteAutorisation contexte, IdentifiantUsager usager, PieceDuDossier piece) {
                lus.add(piece.fichier().nom());
                return vraie.contenu(contexte, usager, piece);
            }
        });
        export = essai.exporter(dossier -> {
            produit = dossier;
            dossier.piecesJointes().ifPresent(joint -> joint.livrees()
                    .forEach(piece -> livres.put(piece.fichier().nom(), joint.contenu(piece))));
            return new PaquetDuDossier("dossier.zip", new byte[] {1}, "ef".repeat(32));
        });
    }

    @Etantdonné("au dossier de santé {int} mesures, {int} alertes, {int} consultations et {int} synthèses")
    public void sante(int mesures, int alertes, int consultations, int syntheses) {
        for (int rang = 0; rang < mesures; rang++) {
            essai.mesures.enregistrer(Mesure.automatique(essai.rita, ICI, Parametre.SATURATION_OXYGENE,
                    new BigDecimal("95"), MAINTENANT.minus(Duration.ofMinutes(rang + 1L)), MAINTENANT, "OXY-1"));
        }
        for (int rang = 0; rang < alertes; rang++) {
            essai.alertes.enregistrer(Alerte.generer(new SignalementAlerte(essai.rita, ICI, "REGLE-SPO2",
                    "saturation basse", NiveauAlerte.CRITIQUE, Parametre.SATURATION_OXYGENE, new BigDecimal("85"),
                    null, 1, UUID.randomUUID(), null), MAINTENANT.minus(Duration.ofHours(rang))));
        }
        IdentifiantValeur teleconsultation = new IdentifiantValeur(essai.banc.referentiels.valeur(ICI,
                Consultation.REFERENTIEL_DU_TYPE, "TELECONSULTATION"));
        for (int rang = 0; rang < consultations; rang++) {
            essai.consultations.enregistrer(Consultation.consigner(new Consultation.Ouverture(essai.rita, ICI,
                    teleconsultation, "suivi", MAINTENANT.minus(Duration.ofDays(rang + 1L)), "inf.essai", null, null,
                    null), MAINTENANT));
        }
        for (int rang = 0; rang < syntheses; rang++) {
            essai.syntheses.enregistrer(new SyntheseClinique(UUID.randomUUID(), essai.rita, ICI,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, MAINTENANT.minus(Duration.ofDays(rang)),
                    MAINTENANT.minus(Duration.ofDays(rang + 3L)), MAINTENANT.minus(Duration.ofDays(rang)), 4,
                    NiveauDePreoccupation.A_SURVEILLER, "Saturation en baisse.", "Vos mesures sont à surveiller.",
                    List.of(new Observation("Saturation", "Baisse de 3 points", "4 mesures")), List.of(), List.of(),
                    "local-" + rang, null));
        }
    }

    @Etantdonné("une photo {string} et un résumé {string} joints au dossier")
    public void joindre(String photo, String resume) {
        JoindreAuDossier joindre = essai.joindre();
        deposees.put(photo, deposer(joindre, "PHOTO_CLINIQUE", photo, JPEG));
        deposees.put(resume, deposer(joindre, "DOCUMENT_CLINIQUE", resume, PDF));
    }

    private UUID deposer(JoindreAuDossier joindre, String categorie, String nom, byte[] contenu) {
        return UUID.fromString(joindre.deposer(essai.infirmiere, essai.rita, new JoindreAuDossier.Depot(
                essai.banc.referentiels.valeur(ICI, CategorieDePieceJointe.REFERENTIEL, categorie), "Pièce " + nom,
                nom, contenu)).identifiant());
    }

    @Et("le résumé retiré du dossier pour {string}")
    public void retirer(String motif) {
        essai.joindre().retirer(essai.infirmiere, essai.rita, deposees.get("resume.pdf"), motif);
    }

    @Quand("le pilotage exporte le dossier complet")
    public void pilotage() {
        resultat = export.exporter(essai.pilote, essai.rita, FormatDuDossierExporte.ARCHIVE);
    }

    @Quand("une personne qui exporte sans consulter les pièces jointes exporte le dossier complet")
    public void sansConsulter() {
        export.exporter(new ContexteAutorisation("exportateur", ICI, Set.of(), Set.of(),
                Set.of("usager.dossier.exporter")), essai.rita, FormatDuDossierExporte.ARCHIVE);
    }

    @Quand("le paquet de l'établissement emporte le dossier")
    public void paquet() {
        assertThat(export.bundlePourLePaquet(ExporterLeDossier.contexteDExport(ICI, "admin.essai"), essai.rita))
                .isPresent();
    }

    @Alors("le dossier exporté compte {int} éléments {string}")
    public void compte(int nombre, String rubrique) {
        assertThat(produit.incluses().stream().filter(incluse -> incluse.rubrique() == RubriqueDuDossier.valueOf(
                rubrique)).findFirst().orElseThrow().elements()).hasSize(nombre);
    }

    @Alors("le dossier exporté décrit {int} pièces jointes")
    public void decrit(int nombre) {
        assertThat(produit.piecesJointes().orElseThrow().pieces()).hasSize(nombre);
    }

    @Et("seule {string} est livrée, identique à son dépôt")
    public void seuleLivree(String nom) {
        assertThat(livres).containsOnlyKeys(nom);
        assertThat(livres.get(nom)).isEqualTo(JPEG);
    }

    @Et("le contenu de {string} n'est jamais lu")
    public void jamaisLu(String nom) {
        assertThat(lus).doesNotContain(nom);
    }

    @Et("aucun contenu de pièce n'est lu")
    public void aucunLu() {
        assertThat(lus).isEmpty();
        assertThat(produit.piecesJointes().orElseThrow().contenusJoints()).isFalse();
    }

    @Alors("les pièces jointes sont exclues pour {string}")
    public void exclues(String raison) {
        assertThat(produit.exclues()).contains(RubriqueExclue.piecesJointes(RaisonDExclusion.valueOf(raison)));
        assertThat(produit.piecesJointes()).isEmpty();
        assertThat(lus).isEmpty();
    }

    @Alors("la trace au journal se termine par {string} et ne nomme aucun fichier")
    public void trace(String fin) {
        assertThat(resultat.precisionAuJournal()).endsWith(fin).doesNotContain("plaie.jpg", "resume.pdf", "Pièce");
    }
}
