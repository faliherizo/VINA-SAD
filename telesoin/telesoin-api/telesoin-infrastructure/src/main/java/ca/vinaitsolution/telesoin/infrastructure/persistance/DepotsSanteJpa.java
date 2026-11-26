package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.sante.AllergieOuIntolerance;
import ca.vinaitsolution.telesoin.domain.sante.Codification;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import ca.vinaitsolution.telesoin.domain.sante.DepotAllergies;
import ca.vinaitsolution.telesoin.domain.sante.DepotConsultations;
import ca.vinaitsolution.telesoin.domain.sante.DepotMedication;
import ca.vinaitsolution.telesoin.domain.sante.DepotProblemes;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import ca.vinaitsolution.telesoin.domain.sante.ProblemeDeSante;
import ca.vinaitsolution.telesoin.domain.sante.ProduitDuRepertoire;
import ca.vinaitsolution.telesoin.domain.sante.RepertoireDesProduits;
import ca.vinaitsolution.telesoin.domain.sante.SignesVitaux;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergiqueDuDossier;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateurs de persistance du dossier de santé.
 *
 * <p>Chaque lecture est filtrée par l'établissement du contexte — deuxième barrière de cloisonnement
 * (AD-05). Le répertoire des produits fait exception : c'est un référentiel public, sans
 * renseignement de santé (AD-35), et l'exception est nommée là où elle apparaît.
 */
public final class DepotsSanteJpa {

    private DepotsSanteJpa() {
    }

    @Repository
    public static class Problemes implements DepotProblemes {

        private final Repositories.ProblemeRepository repository;

        public Problemes(Repositories.ProblemeRepository repository) {
            this.repository = repository;
        }

        @Override
        @Transactional
        public void enregistrer(ProblemeDeSante probleme) {
            SanteJpa.ProblemeJpa jpa = repository.findById(probleme.identifiant())
                    .orElseGet(SanteJpa.ProblemeJpa::new);
            jpa.setIdentifiant(probleme.identifiant());
            jpa.setUsagerId(probleme.usager().valeur());
            jpa.setEtablissement(probleme.etablissement().code());
            jpa.setLibelle(probleme.libelle());
            jpa.setSystemeDeCodage(probleme.codification().map(Codification::systeme).orElse(null));
            jpa.setCode(probleme.codification().map(Codification::code).orElse(null));
            jpa.setConstateA(probleme.constateA());
            jpa.setPrecisionClinique(probleme.precision().orElse(null));
            jpa.setConsigneA(probleme.consigneA());
            jpa.setConsignePar(probleme.consignePar());
            jpa.setStatut(probleme.statut());
            jpa.setResoluA(probleme.resoluA().orElse(null));
            jpa.setResoluPar(probleme.resoluPar().orElse(null));
            jpa.setErroneMotif(probleme.motifDErreur().orElse(null));
            jpa.setErronePar(probleme.marqueErronePar().orElse(null));
            repository.save(jpa);
        }

        @Override
        @Transactional(readOnly = true)
        public Optional<ProblemeDeSante> parIdentifiant(ContexteAutorisation contexte,
                                                        UUID identifiant) {
            return repository.findByIdentifiantAndEtablissement(identifiant,
                    contexte.etablissement().code()).map(DepotsSanteJpa::versDomaine);
        }

        @Override
        @Transactional(readOnly = true)
        public List<ProblemeDeSante> duDossier(ContexteAutorisation contexte,
                                               IdentifiantUsager usager) {
            return repository.findByEtablissementAndUsagerIdOrderByConstateADesc(
                            contexte.etablissement().code(), usager.valeur()).stream()
                    .map(DepotsSanteJpa::versDomaine)
                    .toList();
        }
    }

    @Repository
    public static class Allergies implements DepotAllergies {

        private final Repositories.AllergieRepository repository;
        private final Repositories.StatutAllergiqueRepository statuts;

        public Allergies(Repositories.AllergieRepository repository,
                         Repositories.StatutAllergiqueRepository statuts) {
            this.repository = repository;
            this.statuts = statuts;
        }

        @Override
        @Transactional
        public void enregistrer(AllergieOuIntolerance allergie) {
            SanteJpa.AllergieJpa jpa = repository.findById(allergie.identifiant())
                    .orElseGet(SanteJpa.AllergieJpa::new);
            jpa.setIdentifiant(allergie.identifiant());
            jpa.setUsagerId(allergie.usager().valeur());
            jpa.setEtablissement(allergie.etablissement().code());
            jpa.setSubstance(allergie.substance());
            jpa.setCategorie(allergie.categorie().valeur());
            jpa.setCriticite(allergie.criticite().valeur());
            jpa.setReaction(allergie.reaction().orElse(null));
            jpa.setConsigneeA(allergie.consigneeA());
            jpa.setConsigneePar(allergie.consigneePar());
            jpa.setStatut(allergie.statut());
            jpa.setReviseeA(allergie.reviseeA().orElse(null));
            jpa.setReviseePar(allergie.reviseePar().orElse(null));
            jpa.setMotifDeRevision(allergie.motifDeRevision().orElse(null));
            repository.save(jpa);
        }

        @Override
        @Transactional(readOnly = true)
        public Optional<AllergieOuIntolerance> parIdentifiant(ContexteAutorisation contexte,
                                                              UUID identifiant) {
            return repository.findByIdentifiantAndEtablissement(identifiant,
                    contexte.etablissement().code()).map(DepotsSanteJpa::versDomaine);
        }

        @Override
        @Transactional(readOnly = true)
        public List<AllergieOuIntolerance> duDossier(ContexteAutorisation contexte,
                                                     IdentifiantUsager usager) {
            return repository.findByEtablissementAndUsagerIdOrderBySubstanceAsc(
                            contexte.etablissement().code(), usager.valeur()).stream()
                    .map(DepotsSanteJpa::versDomaine)
                    .toList();
        }

        @Override
        @Transactional
        public void enregistrerLeStatut(StatutAllergiqueDuDossier statut) {
            SanteJpa.StatutAllergiqueJpa jpa = new SanteJpa.StatutAllergiqueJpa();
            jpa.setUsagerId(statut.usager().valeur());
            jpa.setEtablissement(statut.etablissement().code());
            jpa.setEtat(statut.etat());
            jpa.setDeclareA(statut.declareA());
            jpa.setDeclarePar(statut.declarePar());
            statuts.save(jpa);
        }

        @Override
        @Transactional(readOnly = true)
        public Optional<StatutAllergiqueDuDossier> statut(ContexteAutorisation contexte,
                                                          IdentifiantUsager usager) {
            return statuts.findByUsagerIdAndEtablissement(usager.valeur(),
                            contexte.etablissement().code())
                    .map(jpa -> new StatutAllergiqueDuDossier(new IdentifiantUsager(jpa.getUsagerId()),
                            new IdentifiantEtablissement(jpa.getEtablissement()), jpa.getEtat(),
                            jpa.getDeclareA(), jpa.getDeclarePar()));
        }
    }

    @Repository
    public static class Medication implements DepotMedication {

        private final Repositories.MedicationRepository repository;

        public Medication(Repositories.MedicationRepository repository) {
            this.repository = repository;
        }

        @Override
        @Transactional
        public void enregistrer(LigneDeMedication ligne) {
            SanteJpa.MedicationJpa jpa = repository.findById(ligne.identifiant())
                    .orElseGet(SanteJpa.MedicationJpa::new);
            jpa.setIdentifiant(ligne.identifiant());
            jpa.setUsagerId(ligne.usager().valeur());
            jpa.setEtablissement(ligne.etablissement().code());
            jpa.setProduitCode(ligne.codeProduit().orElse(null));
            jpa.setDenominationSaisie(ligne.denominationSaisie());
            jpa.setPosologie(ligne.posologie());
            jpa.setVoie(ligne.voie().valeur());
            jpa.setSource(ligne.source().valeur());
            jpa.setPrescripteur(ligne.prescripteur().orElse(null));
            jpa.setDebutA(ligne.debutA());
            jpa.setConsigneeA(ligne.consigneeA());
            jpa.setConsigneePar(ligne.consigneePar());
            jpa.setDerogationAllergie(ligne.derogationAllergie().orElse(null));
            jpa.setFinA(ligne.finA().orElse(null));
            jpa.setMotifArret(ligne.motifDArret().orElse(null));
            jpa.setArreteePar(ligne.arreteePar().orElse(null));
            repository.save(jpa);
        }

        @Override
        @Transactional(readOnly = true)
        public Optional<LigneDeMedication> parIdentifiant(ContexteAutorisation contexte,
                                                          UUID identifiant) {
            return repository.findByIdentifiantAndEtablissement(identifiant,
                    contexte.etablissement().code()).map(DepotsSanteJpa::versDomaine);
        }

        @Override
        @Transactional(readOnly = true)
        public List<LigneDeMedication> duDossier(ContexteAutorisation contexte,
                                                 IdentifiantUsager usager) {
            return repository.findByEtablissementAndUsagerIdOrderByDebutADesc(
                            contexte.etablissement().code(), usager.valeur()).stream()
                    .map(DepotsSanteJpa::versDomaine)
                    .toList();
        }
    }

    @Repository
    public static class Consultations implements DepotConsultations {

        private final Repositories.ConsultationRepository repository;

        public Consultations(Repositories.ConsultationRepository repository) {
            this.repository = repository;
        }

        @Override
        @Transactional
        public void enregistrer(Consultation consultation) {
            SanteJpa.ConsultationJpa jpa = repository.findById(consultation.identifiant())
                    .orElseGet(SanteJpa.ConsultationJpa::new);
            jpa.setIdentifiant(consultation.identifiant());
            jpa.setUsagerId(consultation.usager().valeur());
            jpa.setEtablissement(consultation.etablissement().code());
            jpa.setType(consultation.type().valeur());
            jpa.setMotif(consultation.motif());
            jpa.setRealiseeA(consultation.realiseeA());
            jpa.setConsigneeA(consultation.consigneeA());
            jpa.setAuteur(consultation.auteur());
            jpa.setReferentielCode(consultation.referentiel()
                    .map(Consultation.ReferentielApplique::code).orElse(null));
            jpa.setReferentielTitre(consultation.referentiel()
                    .map(Consultation.ReferentielApplique::titre).orElse(null));
            jpa.setReferentielVersion(consultation.referentiel()
                    .map(Consultation.ReferentielApplique::version).orElse(null));
            jpa.setConsultationRectifiee(consultation.consultationRectifiee().orElse(null));

            SignesVitaux signes = consultation.signesVitaux();
            jpa.setTemperature(signes.temperature());
            jpa.setTemperatureVoie(signes.voieEventuelle().map(IdentifiantValeur::valeur).orElse(null));
            jpa.setTensionSystolique(signes.tensionSystolique());
            jpa.setTensionDiastolique(signes.tensionDiastolique());
            jpa.setFrequenceCardiaque(signes.frequenceCardiaque());
            jpa.setFrequenceRespiratoire(signes.frequenceRespiratoire());
            jpa.setSaturation(signes.saturation());
            jpa.setGlycemie(signes.glycemie());
            jpa.setPoids(signes.poids());

            jpa.setStatut(consultation.statut());
            jpa.setConstat(consultation.constat().orElse(null));
            jpa.setNiveauDUrgence(consultation.niveauDUrgence().map(IdentifiantValeur::valeur).orElse(null));
            jpa.setSuite(consultation.suite().orElse(null));
            jpa.setCloseA(consultation.closeA().orElse(null));
            jpa.setRectifieePar(consultation.rectifieePar().orElse(null));

            consultation.contexteFige().ifPresent(contexte -> {
                jpa.setProblemesFiges(new ArrayList<>(contexte.problemesActifs()));
                jpa.setMedicationFigee(new ArrayList<>(contexte.medicationActive()));
                jpa.setAllergiesFigees(new ArrayList<>(contexte.allergies()));
            });
            repository.save(jpa);
        }

        @Override
        @Transactional(readOnly = true)
        public Optional<Consultation> parIdentifiant(ContexteAutorisation contexte,
                                                     UUID identifiant) {
            return repository.findByIdentifiantAndEtablissement(identifiant,
                    contexte.etablissement().code()).map(DepotsSanteJpa::versDomaine);
        }

        @Override
        @Transactional(readOnly = true)
        public List<Consultation> duDossier(ContexteAutorisation contexte, IdentifiantUsager usager,
                                            int limite) {
            return repository.findByEtablissementAndUsagerIdOrderByRealiseeADesc(
                            contexte.etablissement().code(), usager.valeur(), Limit.of(limite))
                    .stream()
                    .map(DepotsSanteJpa::versDomaine)
                    .toList();
        }

        @Override
        @Transactional(readOnly = true)
        public List<Consultation> duDossierParPage(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                   Pagination pagination) {
            return repository.findByEtablissementAndUsagerIdOrderByRealiseeAAscIdentifiantAsc(
                            contexte.etablissement().code(), usager.valeur(),
                            PageRequest.of(pagination.numeroPage(), pagination.taillePage()))
                    .stream()
                    .map(DepotsSanteJpa::versDomaine)
                    .toList();
        }
    }

    /**
     * Répertoire des produits.
     *
     * <p>Sans contexte d'autorisation : c'est le seul adaptateur du dossier de santé dans ce cas, et
     * c'est délibéré (AD-35). Il ne sert que des noms de produits.
     */
    @Repository
    public static class Produits implements RepertoireDesProduits {

        private final Repositories.ProduitRepository repository;

        public Produits(Repositories.ProduitRepository repository) {
            this.repository = repository;
        }

        @Override
        @Transactional(readOnly = true)
        public List<ProduitDuRepertoire> rechercher(String terme, int limite) {
            return repository.rechercher(terme.toLowerCase(java.util.Locale.FRENCH),
                            Limit.of(limite)).stream()
                    .map(DepotsSanteJpa::versDomaine)
                    .toList();
        }

        @Override
        @Transactional(readOnly = true)
        public Optional<ProduitDuRepertoire> parCode(String code) {
            return repository.findById(code).map(DepotsSanteJpa::versDomaine);
        }
    }

    private static ProblemeDeSante versDomaine(SanteJpa.ProblemeJpa jpa) {
        Codification codification = jpa.getSystemeDeCodage() == null ? null
                : new Codification(jpa.getSystemeDeCodage(), jpa.getCode());
        return ProblemeDeSante.reconstituer(jpa.getIdentifiant(),
                new ProblemeDeSante.Description(new IdentifiantUsager(jpa.getUsagerId()),
                        new IdentifiantEtablissement(jpa.getEtablissement()), jpa.getLibelle(),
                        codification, jpa.getConstateA(), jpa.getPrecisionClinique()),
                new ProblemeDeSante.Consignation(jpa.getConsignePar(), jpa.getConsigneA()),
                new ProblemeDeSante.EtatPersiste(jpa.getStatut(), jpa.getResoluA(),
                        jpa.getResoluPar(), jpa.getErroneMotif(), jpa.getErronePar()));
    }

    private static AllergieOuIntolerance versDomaine(SanteJpa.AllergieJpa jpa) {
        return AllergieOuIntolerance.reconstituer(jpa.getIdentifiant(),
                new AllergieOuIntolerance.Declaration(new IdentifiantUsager(jpa.getUsagerId()),
                        new IdentifiantEtablissement(jpa.getEtablissement()), jpa.getSubstance(),
                        new IdentifiantValeur(jpa.getCategorie()), new IdentifiantValeur(jpa.getCriticite()),
                        jpa.getReaction()),
                jpa.getConsigneePar(), jpa.getConsigneeA(),
                new AllergieOuIntolerance.EtatPersiste(new IdentifiantValeur(jpa.getCriticite()), jpa.getReaction(),
                        jpa.getStatut(), jpa.getReviseeA(), jpa.getReviseePar(),
                        jpa.getMotifDeRevision()));
    }

    private static LigneDeMedication versDomaine(SanteJpa.MedicationJpa jpa) {
        return LigneDeMedication.reconstituer(jpa.getIdentifiant(),
                new LigneDeMedication.Prescription(new IdentifiantUsager(jpa.getUsagerId()),
                        new IdentifiantEtablissement(jpa.getEtablissement()), jpa.getProduitCode(),
                        jpa.getDenominationSaisie(), jpa.getPosologie(), new IdentifiantValeur(jpa.getVoie()),
                        new IdentifiantValeur(jpa.getSource()), jpa.getPrescripteur(), jpa.getDebutA()),
                new LigneDeMedication.Consignation(jpa.getConsigneePar(), jpa.getConsigneeA(),
                        jpa.getDerogationAllergie()),
                new LigneDeMedication.EtatPersiste(jpa.getFinA(), jpa.getMotifArret(),
                        jpa.getArreteePar()));
    }

    private static Consultation versDomaine(SanteJpa.ConsultationJpa jpa) {
        Consultation.ReferentielApplique referentiel = jpa.getReferentielCode() == null ? null
                : new Consultation.ReferentielApplique(jpa.getReferentielCode(),
                        jpa.getReferentielTitre(),
                        jpa.getReferentielVersion() == null ? 1 : jpa.getReferentielVersion());

        SignesVitaux signes = new SignesVitaux(jpa.getTemperature(),
                jpa.getTemperatureVoie() == null ? null : new IdentifiantValeur(jpa.getTemperatureVoie()),
                jpa.getTensionSystolique(), jpa.getTensionDiastolique(), jpa.getFrequenceCardiaque(),
                jpa.getFrequenceRespiratoire(), jpa.getSaturation(), jpa.getGlycemie(),
                jpa.getPoids());

        Consultation.ContexteFige contexte = jpa.getCloseA() == null ? null
                : new Consultation.ContexteFige(jpa.getProblemesFiges(), jpa.getMedicationFigee(),
                        jpa.getAllergiesFigees());

        return Consultation.reconstituer(jpa.getIdentifiant(),
                new Consultation.Ouverture(new IdentifiantUsager(jpa.getUsagerId()),
                        new IdentifiantEtablissement(jpa.getEtablissement()), new IdentifiantValeur(jpa.getType()),
                        jpa.getMotif(), jpa.getRealiseeA(), jpa.getAuteur(), signes, referentiel,
                        jpa.getConsultationRectifiee()),
                jpa.getConsigneeA(),
                new Consultation.EtatPersiste(jpa.getStatut(), jpa.getConstat(),
                        jpa.getNiveauDUrgence() == null ? null : new IdentifiantValeur(jpa.getNiveauDUrgence()),
                        jpa.getSuite(), jpa.getCloseA(), contexte,
                        jpa.getRectifieePar()));
    }

    private static ProduitDuRepertoire versDomaine(SanteJpa.ProduitJpa jpa) {
        return new ProduitDuRepertoire(jpa.getCode(), jpa.getDenomination(), jpa.getNomGenerique(),
                jpa.getForme(), jpa.getTeneur(), jpa.isActif());
    }
}
