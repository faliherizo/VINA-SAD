package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.application.sante.ConsignerUnSuiviDeLaMedication;
import ca.vinaitsolution.telesoin.application.sante.ConsignerUneAdministration;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLeSuiviDeLaMedication;
import ca.vinaitsolution.telesoin.application.sante.SourcesDuSuiviDeLaMedication;
import ca.vinaitsolution.telesoin.application.sante.SuiviDeLaMedicationALaChronologie;
import ca.vinaitsolution.telesoin.application.sante.VoletsFacultatifsDeLaChronologie;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.application.tache.GererLesTaches;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Banc d'essai de la médication en SAD (US-561, ADR-0176), bâti sur celui de la consignation par champ d'exercice :
 * Rita, son suivi ouvert, l'infirmière et la travailleuse sociale avec leurs champs reconnus, le profil médicamenteux
 * et le volet allergique de US-452, les tâches de la prise en charge. Partagé par les essais unitaires et les
 * scénarios BDD.
 */
public final class MedicationEnSadDEssai {

    public final ConsignationDEssai banc = new ConsignationDEssai().avecLesChampsAttribues();
    public final MedicationEnSadEnMemoire.Administrations administrations =
            new MedicationEnSadEnMemoire.Administrations();
    public final MedicationEnSadEnMemoire.Observations observations = new MedicationEnSadEnMemoire.Observations();
    public final DepotsEnMemoire.Taches taches = new DepotsEnMemoire.Taches();
    public final ContinuiteEnMemoire.Transaction transaction = new ContinuiteEnMemoire.Transaction();
    private final AtomicLong identifiants = new AtomicLong();
    private final PorteeDuDossier portee = PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(),
            banc.usagers, ConsignationDEssai.HORLOGE);
    public final SourcesDuSuiviDeLaMedication sources = new SourcesDuSuiviDeLaMedication(banc.medication,
            administrations, observations, portee, banc.referentiels.consultation());
    public final GererLesTaches gererLesTaches = new GererLesTaches(taches, banc.episodes,
            new DepotsEnMemoire.Organisation(), banc.usagers, new GererLesTaches.Regles(
            new CyclesDeVieDEssai(ConsignationDEssai.HORLOGE).cycles(), etablissement -> false,
            etablissement -> ConsignationDEssai.HORLOGE, (contexte, porteur) -> true), ConsignationDEssai.HORLOGE);

    public final ConsulterLeSuiviDeLaMedication consulter = new ConsulterLeSuiviDeLaMedication(sources);
    public final ConsignerUneAdministration administrer = new ConsignerUneAdministration(sources,
            banc.consignation, ConsignationDEssai.HORLOGE, () -> new UUID(0x561, identifiants.incrementAndGet()));
    public final ConsignerUnSuiviDeLaMedication suivre = new ConsignerUnSuiviDeLaMedication(sources,
            new ConsignerUnSuiviDeLaMedication.Suites(banc.consignation, banc.tenirLesAllergies, gererLesTaches,
                    travail -> transaction.executer(() -> {
                        travail.run();
                        return null;
                    })), ConsignationDEssai.HORLOGE,
            () -> new UUID(0x561, identifiants.incrementAndGet()));

    public IdentifiantUsager rita() {
        return banc.rita.identifiant();
    }

    public ContexteAutorisation infirmiere() {
        return banc.infirmiere;
    }

    public ContexteAutorisation travailleuseSociale() {
        return banc.travailleuseSociale;
    }

    /** Le Metoprolol de Rita, par voie orale, consigné au profil. */
    public UUID metoprolol() {
        return banc.consignerUnMedicament(banc.infirmiere);
    }

    public UUID voie(String code) {
        return banc.referentiels.voie(ConsignationDEssai.ICI, code);
    }

    public UUID adhesion(String code) {
        return banc.referentiels.valeur(ConsignationDEssai.ICI, ObservationDeLaMedication.REFERENTIEL_DE_L_ADHESION,
                code);
    }

    /** Réserve l'administration par cette voie à ce champ d'exercice. */
    public void reserverLaVoie(String voie, String champ) {
        banc.reserver(NatureDeConsignation.ADMINISTRATION_DE_MEDICAMENT, voie(voie).toString(), champ);
    }

    /** Réserve le suivi infirmier de la médication à ce champ d'exercice. */
    public void reserverLeSuivi(String champ) {
        banc.reserverLeVolet(NatureDeConsignation.SUIVI_DE_LA_MEDICATION, champ);
    }

    /** La chronologie du suivi, ajoutée à des volets facultatifs vides. */
    public SuiviDeLaMedicationALaChronologie chronologie() {
        return new SuiviDeLaMedicationALaChronologie(sources, new VoletsFacultatifsDeLaChronologie() {
            @Override
            public List<ca.vinaitsolution.telesoin.application.sante.ConsulterLaChronologie.Entree> recentes(
                    ContexteAutorisation contexte, IdentifiantUsager usager) {
                return List.of();
            }

            @Override
            public List<ca.vinaitsolution.telesoin.application.sante.ConsulterLaChronologie.Entree> toutes(
                    ContexteAutorisation contexte, IdentifiantUsager usager) {
                return List.of();
            }
        });
    }
}
