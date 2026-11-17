package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.protocole.BrouillonProtocole;
import ca.vinaitsolution.telesoin.domain.protocole.DepotRedactionProtocoles;
import ca.vinaitsolution.telesoin.domain.protocole.ParametreSuivi;
import ca.vinaitsolution.telesoin.domain.protocole.RegleAlerte;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.protocole.VersionPubliee;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persistance de la rédaction des protocoles.
 *
 * <p>La <strong>publication est l'acte qui rend une règle active</strong> : elle recopie les règles
 * du brouillon dans la table {@code regle_alerte} qu'interroge le moteur d'évaluation. Un brouillon
 * n'y figure jamais — c'est ce qui garantit qu'un protocole en cours de rédaction ne peut pas
 * déclencher d'alerte réelle.
 */
@Repository
public class DepotRedactionProtocolesJpa implements DepotRedactionProtocoles {

    private final Repositories.ProtocoleBrouillonRepository brouillons;
    private final Repositories.ProtocoleVersionRepository versions;
    private final Repositories.RegleAlerteRepository regles;

    public DepotRedactionProtocolesJpa(Repositories.ProtocoleBrouillonRepository brouillons,
                                       Repositories.ProtocoleVersionRepository versions,
                                       Repositories.RegleAlerteRepository regles) {
        this.brouillons = brouillons;
        this.versions = versions;
        this.regles = regles;
    }

    @Override
    @Transactional
    public void enregistrerBrouillon(BrouillonProtocole brouillon) {
        ProtocoleBrouillonJpa entite = brouillons.findById(brouillon.code())
                .orElseGet(ProtocoleBrouillonJpa::new);

        entite.setCode(brouillon.code());
        entite.setEtablissement(brouillon.etablissement().code());
        entite.setLibelle(brouillon.libelle());
        entite.setModifiePar(brouillon.modifiePar());
        entite.setModifieA(brouillon.modifieA());

        // Remplacement complet plutôt que rapprochement ligne à ligne : un brouillon est un tout,
        // et une réconciliation partielle laisserait des paramètres orphelins au moindre écart.
        entite.getParametres().clear();
        for (ParametreSuivi parametre : brouillon.parametres()) {
            ProtocoleBrouillonJpa.ParametreJpa ligne = new ProtocoleBrouillonJpa.ParametreJpa();
            ligne.setProtocole(entite);
            ligne.setParametre(parametre.parametre());
            ligne.setFrequenceSecondes(parametre.frequence().getSeconds());
            ligne.setToleranceSecondes(parametre.tolerance().getSeconds());
            parametre.seuilEventuel().ifPresent(seuil -> {
                ligne.setSeuilInferieur(seuil.borneInferieure());
                ligne.setSeuilSuperieur(seuil.borneSuperieure());
            });
            entite.getParametres().add(ligne);
        }

        entite.getRegles().clear();
        for (RegleAlerte regle : brouillon.regles()) {
            entite.getRegles().add(versLigneDeRegle(entite, regle));
        }

        entite.getQuestionnaires().clear();
        entite.getQuestionnaires().addAll(brouillon.questionnaires());

        brouillons.save(entite);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BrouillonProtocole> brouillon(ContexteAutorisation contexte, String code) {
        return brouillons.findByCodeAndEtablissement(code, contexte.etablissement().code())
                .map(DepotRedactionProtocolesJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BrouillonProtocole> brouillons(ContexteAutorisation contexte, Pagination pagination) {
        var resultat = brouillons.findByEtablissementOrderByModifieADesc(
                contexte.etablissement().code(),
                PageRequest.of(pagination.numeroPage(), pagination.taillePage()));

        return Page.de(resultat.getContent().stream()
                .map(DepotRedactionProtocolesJpa::versDomaine).toList(),
                pagination, resultat.getTotalElements());
    }

    @Override
    @Transactional
    public void publier(VersionPubliee version) {
        ProtocoleVersionJpa entite = new ProtocoleVersionJpa();
        entite.setCode(version.code());
        entite.setNumeroVersion(version.numeroVersion());
        entite.setEtablissement(version.etablissement().code());
        entite.setLibelle(version.libelle());
        entite.setPublieeA(version.publieeA());
        entite.setPublieePar(version.publieePar());

        for (ParametreSuivi parametre : version.parametres()) {
            ProtocoleVersionJpa.ParametreJpa ligne = new ProtocoleVersionJpa.ParametreJpa();
            ligne.setVersion(entite);
            ligne.setParametre(parametre.parametre());
            ligne.setFrequenceSecondes(parametre.frequence().getSeconds());
            ligne.setToleranceSecondes(parametre.tolerance().getSeconds());
            parametre.seuilEventuel().ifPresent(seuil -> {
                ligne.setSeuilInferieur(seuil.borneInferieure());
                ligne.setSeuilSuperieur(seuil.borneSuperieure());
            });
            entite.getParametres().add(ligne);
        }
        entite.getQuestionnaires().addAll(version.questionnaires());
        versions.save(entite);

        // Les règles deviennent actives : c'est la publication, et elle seule, qui les met en vigueur.
        List<RegleAlerteJpa> aEnregistrer = new ArrayList<>();
        for (RegleAlerte regle : version.regles()) {
            RegleAlerteJpa ligne = new RegleAlerteJpa();
            ligne.setCodeProtocole(version.code());
            ligne.setVersionProtocole(version.numeroVersion());
            ligne.setCode(regle.code());
            ligne.setParametre(regle.parametre());
            ligne.setNiveau(regle.niveau());
            appliquerLeType(regle, ligne);
            aEnregistrer.add(ligne);
        }
        regles.saveAll(aEnregistrer);
    }

    @Override
    @Transactional(readOnly = true)
    public int prochainNumeroDeVersion(ContexteAutorisation contexte, String code) {
        return versions.dernierNumero(code, contexte.etablissement().code())
                .map(dernier -> dernier + 1)
                .orElse(1);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VersionPubliee> versions(ContexteAutorisation contexte, String code) {
        return versions.findByCodeAndEtablissementOrderByNumeroVersionDesc(
                        code, contexte.etablissement().code())
                .stream()
                .map(entite -> versDomaine(entite, reglesDe(entite)))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VersionPubliee> version(ContexteAutorisation contexte, String code,
                                            int numeroVersion) {
        return versions.findByCodeAndNumeroVersionAndEtablissement(code, numeroVersion,
                        contexte.etablissement().code())
                .map(entite -> versDomaine(entite, reglesDe(entite)));
    }

    private List<RegleAlerte> reglesDe(ProtocoleVersionJpa entite) {
        return regles.findByCodeProtocoleAndVersionProtocole(entite.getCode(),
                        entite.getNumeroVersion())
                .stream()
                .map(MappeursJpa::versDomaine)
                .toList();
    }

    // ------------------------------------------------------------------ Traductions

    private static BrouillonProtocole versDomaine(ProtocoleBrouillonJpa entite) {
        List<ParametreSuivi> parametres = entite.getParametres().stream()
                .map(ligne -> new ParametreSuivi(
                        ligne.getParametre(),
                        Duration.ofSeconds(ligne.getFrequenceSecondes()),
                        Duration.ofSeconds(ligne.getToleranceSecondes()),
                        versSeuil(ligne.getSeuilInferieur(), ligne.getSeuilSuperieur())))
                .toList();

        List<RegleAlerte> regles = entite.getRegles().stream()
                .map(DepotRedactionProtocolesJpa::versRegle)
                .toList();

        return BrouillonProtocole.reconstituer(entite.getCode(),
                new IdentifiantEtablissement(entite.getEtablissement()), entite.getLibelle(),
                parametres, regles, List.copyOf(entite.getQuestionnaires()),
                entite.getModifiePar(), entite.getModifieA());
    }

    private static VersionPubliee versDomaine(ProtocoleVersionJpa entite, List<RegleAlerte> regles) {
        List<ParametreSuivi> parametres = entite.getParametres().stream()
                .map(ligne -> new ParametreSuivi(
                        ligne.getParametre(),
                        Duration.ofSeconds(ligne.getFrequenceSecondes()),
                        Duration.ofSeconds(ligne.getToleranceSecondes()),
                        versSeuil(ligne.getSeuilInferieur(), ligne.getSeuilSuperieur())))
                .toList();

        return new VersionPubliee(entite.getCode(), entite.getNumeroVersion(),
                new IdentifiantEtablissement(entite.getEtablissement()), entite.getLibelle(),
                parametres, regles, List.copyOf(entite.getQuestionnaires()),
                entite.getPublieeA(), entite.getPublieePar());
    }

    private static RegleAlerte versRegle(ProtocoleBrouillonJpa.RegleJpa ligne) {
        return switch (ligne.getTypeRegle()) {
            case HORS_SEUIL -> new RegleAlerte.HorsSeuil(ligne.getCode(), ligne.getParametre(),
                    ligne.getNiveau());
            case VARIATION_SUR_FENETRE -> new RegleAlerte.VariationSurFenetre(ligne.getCode(),
                    ligne.getParametre(), ligne.getNiveau(), ligne.getDeltaDeclencheur(),
                    Duration.ofSeconds(ligne.getFenetreSecondes()));
            case ABSENCE_DE_MESURE -> new RegleAlerte.AbsenceDeMesure(ligne.getCode(),
                    ligne.getParametre(), ligne.getNiveau(), ligne.getOccurrencesConsecutives());
            case SUR_REPONSE -> new RegleAlerte.ReponseAuQuestionnaire(ligne.getCode(),
                    ligne.getParametre(), ligne.getNiveau(), ligne.getCodeQuestionnaire(),
                    ligne.getCodeQuestion(),
                    MappeursJpa.codesDe(ligne.getReponsesDeclenchantes()),
                    Duration.ofSeconds(ligne.getFenetreSecondes()),
                    Boolean.TRUE.equals(ligne.getExigeMesureHorsSeuil()));
        };
    }

    private ProtocoleBrouillonJpa.RegleJpa versLigneDeRegle(ProtocoleBrouillonJpa protocole,
                                                            RegleAlerte regle) {
        ProtocoleBrouillonJpa.RegleJpa ligne = new ProtocoleBrouillonJpa.RegleJpa();
        ligne.setProtocole(protocole);
        ligne.setCode(regle.code());
        ligne.setParametre(regle.parametre());
        ligne.setNiveau(regle.niveau());

        switch (regle) {
            case RegleAlerte.HorsSeuil ignore ->
                    ligne.setTypeRegle(RegleAlerteJpa.TypeRegle.HORS_SEUIL);
            case RegleAlerte.VariationSurFenetre variation -> {
                ligne.setTypeRegle(RegleAlerteJpa.TypeRegle.VARIATION_SUR_FENETRE);
                ligne.setDeltaDeclencheur(variation.deltaDeclencheur());
                ligne.setFenetreSecondes(variation.fenetre().getSeconds());
            }
            case RegleAlerte.AbsenceDeMesure absence -> {
                ligne.setTypeRegle(RegleAlerteJpa.TypeRegle.ABSENCE_DE_MESURE);
                ligne.setOccurrencesConsecutives(absence.occurrencesConsecutives());
            }
            case RegleAlerte.ReponseAuQuestionnaire surReponse -> {
                ligne.setTypeRegle(RegleAlerteJpa.TypeRegle.SUR_REPONSE);
                ligne.setCodeQuestionnaire(surReponse.codeQuestionnaire());
                ligne.setCodeQuestion(surReponse.codeQuestion());
                ligne.setReponsesDeclenchantes(String.join(",", surReponse.valeursDeclenchantes()));
                ligne.setFenetreSecondes(surReponse.fenetre().getSeconds());
                ligne.setExigeMesureHorsSeuil(surReponse.exigeMesureHorsSeuil());
            }
            case RegleAlerte.Conjonction ignore -> throw new UnsupportedOperationException(
                    "La conjonction générale n'est pas éditable : sa représentation demanderait une "
                            + "table d'arbre, et sa saisie un constructeur d'expressions booléennes. "
                            + "La combinaison mesure ⊕ réponse s'exprime par une règle « sur "
                            + "réponse » exigeant la mesure hors seuil.");
        }
        return ligne;
    }

    private void appliquerLeType(RegleAlerte regle, RegleAlerteJpa ligne) {
        switch (regle) {
            case RegleAlerte.HorsSeuil ignore ->
                    ligne.setTypeRegle(RegleAlerteJpa.TypeRegle.HORS_SEUIL);
            case RegleAlerte.VariationSurFenetre variation -> {
                ligne.setTypeRegle(RegleAlerteJpa.TypeRegle.VARIATION_SUR_FENETRE);
                ligne.setDeltaDeclencheur(variation.deltaDeclencheur());
                ligne.setFenetreSecondes(variation.fenetre().getSeconds());
            }
            case RegleAlerte.AbsenceDeMesure absence -> {
                ligne.setTypeRegle(RegleAlerteJpa.TypeRegle.ABSENCE_DE_MESURE);
                ligne.setOccurrencesConsecutives(absence.occurrencesConsecutives());
            }
            case RegleAlerte.ReponseAuQuestionnaire surReponse -> {
                ligne.setTypeRegle(RegleAlerteJpa.TypeRegle.SUR_REPONSE);
                ligne.setCodeQuestionnaire(surReponse.codeQuestionnaire());
                ligne.setCodeQuestion(surReponse.codeQuestion());
                ligne.setReponsesDeclenchantes(String.join(",", surReponse.valeursDeclenchantes()));
                ligne.setFenetreSecondes(surReponse.fenetre().getSeconds());
                ligne.setExigeMesureHorsSeuil(surReponse.exigeMesureHorsSeuil());
            }
            case RegleAlerte.Conjonction ignore -> throw new UnsupportedOperationException(
                    "La conjonction générale n'est pas publiable depuis l'éditeur.");
        }
    }

    private static Seuil versSeuil(BigDecimal inferieur, BigDecimal superieur) {
        return inferieur == null && superieur == null ? null : new Seuil(inferieur, superieur);
    }
}
