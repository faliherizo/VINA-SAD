package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.sante.ConsulterLaChronologie;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.FormatMessage;
import ca.vinaitsolution.telesoin.domain.objetconnecte.ModeleAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.ProtocoleTransport;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergie;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergiqueDuDossier;
import ca.vinaitsolution.telesoin.domain.sante.StatutConsultation;
import ca.vinaitsolution.telesoin.domain.sante.StatutProbleme;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.clientexterne.ScopeDEchange;
import ca.vinaitsolution.telesoin.domain.cles.NatureDEvenementDeCle;
import ca.vinaitsolution.telesoin.domain.communication.EtatAppel;
import ca.vinaitsolution.telesoin.domain.communication.Message;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.conservation.ActionALEcheance;
import ca.vinaitsolution.telesoin.domain.conservation.FormatDuPaquetDArchive;
import ca.vinaitsolution.telesoin.domain.conservation.IssueDeLEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.LieuDArchivage;
import ca.vinaitsolution.telesoin.domain.conservation.ObjetConserve;
import ca.vinaitsolution.telesoin.domain.conservation.PointDeDepart;
import ca.vinaitsolution.telesoin.domain.conservation.SituationDeLEpuration;
import ca.vinaitsolution.telesoin.domain.continuite.NatureDeCharge;
import ca.vinaitsolution.telesoin.domain.demande.StatutDOrientation;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitRecuDICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.NatureDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation;
import ca.vinaitsolution.telesoin.domain.journal.EcartDAncrage;
import ca.vinaitsolution.telesoin.domain.journal.MotifDeRupture;
import ca.vinaitsolution.telesoin.domain.libelle.PhraseRedigee;
import ca.vinaitsolution.telesoin.domain.parc.EtatAppareil;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.StatutDuPartenaire;
import ca.vinaitsolution.telesoin.domain.plan.ComparaisonDeVersions;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.plan.SituationDeLaVersion;
import ca.vinaitsolution.telesoin.domain.questionnaire.Licence;
import ca.vinaitsolution.telesoin.domain.route.ApplicationDuPlan;
import ca.vinaitsolution.telesoin.domain.route.AvisDAffectation;
import ca.vinaitsolution.telesoin.domain.route.RaisonDeNonAffectation;
import ca.vinaitsolution.telesoin.domain.route.RouteExecutee;
import ca.vinaitsolution.telesoin.domain.soutien.PorteeDuSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.SituationDeLAcces;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.CatalogueDesLibellesParRessources;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Les valeurs codées que le serveur expose, dans la langue de la requête (critère 1.2, ADR-0123).
 *
 * <p>Ce qui est protégé : le fichier français reprend, mot pour mot, le libellé du domaine — sans quoi une page
 * française changerait de texte selon le chemin qui l'a servie —, et chaque constante exposée est traduite.
 */
@DisplayName("Libellés des valeurs codées exposées (critère 1.2, ADR-0123)")
class LibellesDesValeursTest {

    private static final LangueDeLibelle ANGLAIS = new LangueDeLibelle("en");
    private final CatalogueDesLibelles catalogue = CatalogueDesLibellesParRessources.desValeurs().charger();

    @AfterEach
    void sansRequete() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static <E extends Enum<E>> List<Map.Entry<E, String>> libelles(E[] valeurs, Function<E, String> libelle) {
        return java.util.Arrays.stream(valeurs).map(valeur -> Map.entry(valeur, libelle.apply(valeur))).toList();
    }

    @Test
    @DisplayName("chaque constante exposée est déclarée en français mot pour mot, et traduite en anglais")
    void concordanceAvecLeDomaine() {
        List<Map.Entry<? extends Enum<?>, String>> exposees = new ArrayList<>();
        exposees.addAll(libelles(ProtocoleTransport.values(), ProtocoleTransport::libelle));
        exposees.addAll(libelles(FormatMessage.values(), FormatMessage::libelle));
        exposees.addAll(libelles(FamilleAppareil.values(), FamilleAppareil::libelle));
        exposees.addAll(libelles(Parametre.values(), Parametre::libelle));
        exposees.addAll(libelles(ModeCollecte.values(), ModeCollecte::libelle));
        exposees.addAll(libelles(ModeleAppareil.StatutCommercial.values(), ModeleAppareil.StatutCommercial::libelle));
        exposees.addAll(libelles(TypeQuestion.values(), TypeQuestion::libelle));
        // Valeurs rédigées par la couche application dans ses vues (extension 2026-12-01).
        exposees.addAll(libelles(StatutProbleme.values(), StatutProbleme::libelle));
        exposees.addAll(libelles(StatutAllergie.values(), StatutAllergie::libelle));
        exposees.addAll(libelles(StatutConsultation.values(), StatutConsultation::libelle));
        exposees.addAll(libelles(StatutAllergiqueDuDossier.Etat.values(), StatutAllergiqueDuDossier.Etat::libelle));
        exposees.addAll(libelles(ConsulterLaChronologie.Nature.values(), ConsulterLaChronologie.Nature::libelle));
        exposees.addAll(libelles(ActeJournalise.values(), ActeJournalise::libelle));
        exposees.addAll(libelles(OrigineTache.values(), OrigineTache::libelle));
        exposees.addAll(libelles(SourceUsager.values(), SourceUsager::libelle));
        // Valeurs des autres vues de la couche application (fin de l'extension du 2026-12-01).
        exposees.addAll(libelles(MotifDeRupture.values(), MotifDeRupture::libelle));
        exposees.addAll(libelles(EcartDAncrage.Motif.values(), EcartDAncrage.Motif::libelle));
        exposees.addAll(libelles(ScopeDEchange.values(), ScopeDEchange::libelle));
        exposees.addAll(libelles(EtatSuivi.values(), EtatSuivi::libelle));
        exposees.addAll(libelles(StatutDeMessage.values(), StatutDeMessage::enClair));
        exposees.addAll(libelles(FaitRecuDICLSC.Nature.values(), FaitRecuDICLSC.Nature::enClair));
        exposees.addAll(libelles(NatureDeSituation.values(), NatureDeSituation::enClair));
        exposees.addAll(libelles(DoublonDUsagers.Origine.values(), DoublonDUsagers.Origine::enClair));
        exposees.addAll(libelles(DoublonDUsagers.Etat.values(), DoublonDUsagers.Etat::enClair));
        exposees.addAll(libelles(TraitementSoumisAuConsentement.values(), TraitementSoumisAuConsentement::enClair));
        exposees.addAll(libelles(RubriqueDuDossier.values(), RubriqueDuDossier::libelle));
        exposees.addAll(libelles(NatureDEvenementDeCle.values(), NatureDEvenementDeCle::libelle));
        exposees.addAll(libelles(Message.RoleAuteur.values(), Message.RoleAuteur::libelle));
        exposees.addAll(libelles(EtatAppel.values(), EtatAppel::libelle));
        exposees.addAll(libelles(LieuDArchivage.values(), LieuDArchivage::libelle));
        exposees.addAll(libelles(FormatDuPaquetDArchive.values(), FormatDuPaquetDArchive::libelle));
        exposees.addAll(libelles(ObjetConserve.values(), ObjetConserve::libelle));
        exposees.addAll(libelles(ActionALEcheance.values(), ActionALEcheance::libelle));
        exposees.addAll(libelles(IssueDeLEpuration.values(), IssueDeLEpuration::libelle));
        exposees.addAll(libelles(SituationDeLEpuration.values(), SituationDeLEpuration::libelle));
        exposees.addAll(libelles(PointDeDepart.values(), PointDeDepart::libelle));
        exposees.addAll(libelles(StatutDOrientation.values(), StatutDOrientation::libelle));
        exposees.addAll(libelles(NiveauDePreoccupation.values(), NiveauDePreoccupation::libelle));
        exposees.addAll(libelles(EtatAppareil.values(), EtatAppareil::libelle));
        exposees.addAll(libelles(NatureDAvis.values(), NatureDAvis::libelle));
        exposees.addAll(libelles(StatutDuPartenaire.values(), StatutDuPartenaire::libelle));
        exposees.addAll(libelles(Responsable.Nature.values(), Responsable.Nature::enClair));
        exposees.addAll(libelles(EtatDeLElement.values(), EtatDeLElement::enClair));
        exposees.addAll(libelles(SituationDeLaVersion.values(), SituationDeLaVersion::enClair));
        exposees.addAll(libelles(ComparaisonDeVersions.Nature.values(), ComparaisonDeVersions.Nature::enClair));
        exposees.addAll(libelles(ComparaisonDeVersions.NatureDInscription.values(),
                ComparaisonDeVersions.NatureDInscription::enClair));
        exposees.addAll(libelles(ApplicationDuPlan.RaisonDeMaintien.values(),
                ApplicationDuPlan.RaisonDeMaintien::enClair));
        exposees.addAll(libelles(AvisDAffectation.Nature.values(), AvisDAffectation.Nature::enClair));
        exposees.addAll(libelles(RaisonDeNonAffectation.values(), RaisonDeNonAffectation::enClair));
        exposees.addAll(libelles(RouteExecutee.Ponctualite.values(), RouteExecutee.Ponctualite::enClair));
        exposees.addAll(libelles(NatureDeCharge.values(), NatureDeCharge::libelle));
        exposees.addAll(libelles(Licence.values(), Licence::libelle));
        exposees.addAll(libelles(PorteeDuSoutien.values(), PorteeDuSoutien::libelle));
        exposees.addAll(libelles(SituationDeLAcces.values(), SituationDeLAcces::enClair));

        exposees.forEach(exposee -> {
            var cle = LibellesDesValeurs.cle(exposee.getKey());
            assertThat(catalogue.traduction(cle, LangueDeLibelle.FRANCAIS)).as(cle.valeur()).contains(exposee.getValue());
            assertThat(catalogue.traduction(cle, ANGLAIS)).as(cle.valeur()).isPresent();
        });
        assertThat(catalogue.cles()).as("valeurs exposées et phrases composées, rien d'autre")
                .hasSize(exposees.size() + ConsulterLaChronologie.TITRES_COMPOSES.size());
    }

    @Test
    @DisplayName("en anglais, la traduction; en français, sans requête ou sans traduction, le libellé du domaine")
    void selonLaLangueDemandee() {
        LibellesDesValeurs valeurs = new LibellesDesValeurs();
        assertThat(valeurs.libelle(FamilleAppareil.BALANCE, "Balance")).as("hors requête").isEqualTo("Balance");

        requeteEn("en-CA,en;q=0.9");
        assertThat(valeurs.libelle(FamilleAppareil.BALANCE, "Balance")).isEqualTo("Scale");
        assertThat(valeurs.libelle(ModeleAppareil.StatutCommercial.FIN_DE_VIE_ANNONCEE, "x"))
                .isEqualTo("End of life announced");
        assertThat(valeurs.libelle(LangueInconnue.HORS_FICHIER, "Hors fichier")).isEqualTo("Hors fichier");

        requeteEn("fr-CA");
        assertThat(valeurs.libelle(FamilleAppareil.BALANCE, "Balance")).isEqualTo("Balance");
    }

    @Test
    @DisplayName("une énumération imbriquée est préfixée de sa classe : deux « Etat » du domaine ne se confondent pas")
    void cleDUneEnumerationImbriquee() {
        assertThat(LibellesDesValeurs.cle(DoublonDUsagers.Etat.PROPOSE).valeur())
                .isEqualTo("valeur.doublon-dusagers-etat.propose");
        assertThat(LibellesDesValeurs.cle(FamilleAppareil.BALANCE).valeur()).isEqualTo("valeur.famille-appareil.balance");
    }

    @Test
    @DisplayName("une phrase composée : le gabarit du code en français, la traduction remplie des mêmes données ailleurs")
    void phraseSelonLaLangueDemandee() {
        LibellesDesValeurs valeurs = new LibellesDesValeurs();
        PhraseRedigee resolution = PhraseRedigee.de("phrase.chronologie.resolution", "Résolution — {{probleme}}",
                "probleme", "Pneumonie");
        PhraseRedigee inconnue = PhraseRedigee.de("phrase.essai.inconnue", "Inconnue — {{x}}", "x", "y");
        assertThat(valeurs.phrase(resolution)).as("hors requête").isEqualTo("Résolution — Pneumonie");

        requeteEn("en");
        assertThat(valeurs.phrase(resolution)).isEqualTo("Resolution — Pneumonie");
        assertThat(valeurs.phrase(inconnue)).as("clé non traduite").isEqualTo("Inconnue — y");

        requeteEn("fr-CA");
        assertThat(valeurs.phrase(resolution)).isEqualTo("Résolution — Pneumonie");
    }

    private enum LangueInconnue { HORS_FICHIER }

    private static void requeteEn(String langue) {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.addHeader("Accept-Language", langue);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(requete));
    }
}
