package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.domain.objetconnecte.AppairageAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DepotObjetsConnectes;
import ca.vinaitsolution.telesoin.domain.objetconnecte.TrameRecue;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur de persistance des appairages et des trames d'objets connectés. */
@Repository
public class DepotObjetsConnectesJpa implements DepotObjetsConnectes {

    private static final int CHARGE_MAXIMALE = 4000;
    private static final String INCONNU = "INCONNU";

    private final Repositories.AppairageAppareilRepository appairages;
    private final Repositories.TrameObjetConnecteRepository trames;
    private final CloisonnementDeLaBase cloisonnement;

    public DepotObjetsConnectesJpa(Repositories.AppairageAppareilRepository appairages,
                                   Repositories.TrameObjetConnecteRepository trames,
                                   CloisonnementDeLaBase cloisonnement) {
        this.appairages = appairages;
        this.trames = trames;
        this.cloisonnement = cloisonnement;
    }

    @Override
    @Transactional
    public void enregistrerAppairage(AppairageAppareil appairage) {
        AppairageAppareilJpa entite = appairages
                .actifPourAppareil(appairage.numeroDeSerie()).stream().findFirst()
                .filter(existant -> existant.getUsagerId().equals(appairage.usager().valeur()))
                .orElseGet(AppairageAppareilJpa::new);

        if (entite.getIdentifiant() == null) {
            entite.setIdentifiant(UUID.randomUUID());
        }
        entite.setNumeroDeSerie(appairage.numeroDeSerie());
        entite.setCodeModele(appairage.codeModele());
        entite.setUsagerId(appairage.usager().valeur());
        entite.setEtablissement(appairage.etablissement().code());
        entite.setAppairePar(appairage.appairePar());
        entite.setAppaireA(appairage.appairéA());
        entite.setTermineA(appairage.termineA().orElse(null));
        entite.setMotifDeFin(appairage.motifDeFin().orElse(null));
        appairages.save(entite);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AppairageAppareil> appairageActif(String numeroDeSerie) {
        return appairages.actifPourAppareil(normaliser(numeroDeSerie)).stream().findFirst()
                .map(DepotObjetsConnectesJpa::versDomaine);
    }

    /**
     * Un appareil n'est apparié qu'à un usager, tous établissements confondus : la vérification se fait hors
     * cloisonnement, nommément, et ne rend qu'un booléen (ADR-0090).
     */
    @Override
    public boolean appareilApparie(String numeroDeSerie) {
        return cloisonnement.contourner(MotifDeContournement.VERIFICATION_D_UNICITE,
                () -> !appairages.actifPourAppareil(normaliser(numeroDeSerie)).isEmpty());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AppairageAppareil> appairageActif(ContexteAutorisation contexte,
                                                      String numeroDeSerie) {
        return appairages.actifDansLEtablissement(normaliser(numeroDeSerie),
                        contexte.etablissement().code())
                .stream().findFirst().map(DepotObjetsConnectesJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppairageAppareil> appairagesDe(ContexteAutorisation contexte,
                                                IdentifiantUsager usager) {
        return appairages.findByUsagerIdAndEtablissementOrderByAppaireADesc(usager.valeur(),
                        contexte.etablissement().code())
                .stream().map(DepotObjetsConnectesJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AppairageAppareil> appairages(ContexteAutorisation contexte, Pagination pagination) {
        var resultat = appairages.findByEtablissementOrderByAppaireADesc(
                contexte.etablissement().code(),
                PageRequest.of(pagination.numeroPage(), pagination.taillePage()));
        return Page.de(resultat.getContent().stream().map(DepotObjetsConnectesJpa::versDomaine)
                .toList(), pagination, resultat.getTotalElements());
    }

    /**
     * La trame d'un appareil inconnu n'a pas d'établissement : elle s'archive sous le code {@code INCONNU}, hors
     * cloisonnement et nommément (critère 13.9, ADR-0090); toute autre s'archive sous la portée courante.
     */
    @Override
    public void archiverLaTrame(TrameRecue trame, String etablissement, String resultat) {
        if (INCONNU.equals(etablissement)) {
            cloisonnement.contourner(MotifDeContournement.APPAREIL_INCONNU, () -> {
                archiver(trame, etablissement, resultat);
                return null;
            });
            return;
        }
        archiver(trame, etablissement, resultat);
    }

    private void archiver(TrameRecue trame, String etablissement, String resultat) {
        TrameRecueJpa entite = new TrameRecueJpa();
        entite.setNumeroDeSerie(trame.numeroDeSerieAppareil());
        entite.setCodeModele(trame.codeModele());
        entite.setEtablissement(etablissement);
        entite.setCharge(representer(trame));
        entite.setRecueA(trame.recueA());
        // Le motif du refus est tronqué plutôt que de faire échouer l'archivage : perdre la trace
        // d'une trame refusée serait perdre précisément ce qu'on cherchait à conserver.
        entite.setResultat(resultat.length() > 512 ? resultat.substring(0, 512) : resultat);
        // Écrite sous la portée de l'appel, et non à la validation d'une transaction englobante.
        trames.saveAndFlush(entite);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TrameArchivee> trames(ContexteAutorisation contexte, String numeroDeSerie,
                                      Pagination pagination) {
        String etablissement = contexte.etablissement().code();
        var page = PageRequest.of(pagination.numeroPage(), pagination.taillePage());

        var resultat = numeroDeSerie == null || numeroDeSerie.isBlank()
                ? trames.findByEtablissementOrderByRecueADesc(etablissement, page)
                : trames.findByEtablissementAndNumeroDeSerieOrderByRecueADesc(etablissement,
                        normaliser(numeroDeSerie), page);

        return Page.de(resultat.getContent().stream()
                        .map(entite -> new TrameArchivee(entite.getNumeroDeSerie(),
                                entite.getCodeModele(), entite.getCharge(), entite.getRecueA(),
                                entite.getResultat()))
                        .toList(), pagination, resultat.getTotalElements());
    }

    /**
     * Représentation lisible de la charge : hexadécimal pour le binaire, couples clé/valeur sinon.
     *
     * <p>L'hexadécimal est retenu plutôt que le base64 parce qu'une trame se relit octet par octet
     * quand on cherche pourquoi elle n'a pas été décodée — ce que le base64 interdit.
     */
    private static String representer(TrameRecue trame) {
        String texte = trame.estBinaire()
                ? HexFormat.of().withUpperCase().formatHex(trame.charge())
                : trame.champs().toString();
        return texte.length() > CHARGE_MAXIMALE ? texte.substring(0, CHARGE_MAXIMALE) : texte;
    }

    private static String normaliser(String numeroDeSerie) {
        return numeroDeSerie == null ? null : numeroDeSerie.trim().toUpperCase();
    }

    private static AppairageAppareil versDomaine(AppairageAppareilJpa entite) {
        return AppairageAppareil.reconstituer(entite.getNumeroDeSerie(), entite.getCodeModele(),
                new IdentifiantUsager(entite.getUsagerId()),
                new IdentifiantEtablissement(entite.getEtablissement()), entite.getAppairePar(),
                entite.getAppaireA(), entite.getTermineA(), entite.getMotifDeFin());
    }
}
