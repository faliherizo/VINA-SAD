--liquibase formatted sql

--changeset telesoin:082-conservation-gel-et-epuration
--comment Devis 16.19 et 16.14 (ADR-0036) : calendrier de conservation versionné, gels, propositions d'épuration approuvées par une autre personne, rapports d'exécution, ancres du journal épuré.
--
-- Les catégories du calendrier sont un référentiel (valeur_referentiel, 037), semé à la première
-- lecture : « Dossier de l'usager » et « Journal d'utilisation ». Aucune règle n'est insérée ici :
-- la plateforme n'invente aucune durée légale. Sans règle, une catégorie est « à fixer par
-- l'établissement » et rien n'en est détruit.
--
-- Tout est en ajout seul : une version de règle, un gel, sa levée, une proposition, sa décision, son
-- rapport et une ancre ne se modifient ni ne se retirent. Chaque table porte l'établissement : l'export
-- complet l'emporte, la destruction de fin de contrat l'efface (seule exception au verrou). La
-- destruction d'un usager, elle, laisse les gels et les éléments d'épuration qui le nomment : ce sont
-- les preuves de la décision (PerimetreDeLaDestruction), qui ne portent que son identifiant technique.

create table regle_de_conservation (
    identifiant             uuid          primary key,
    etablissement           varchar(32)   not null references etablissement (code),
    categorie_valeur_id     uuid          not null references valeur_referentiel (id),
    version                 integer       not null,
    duree_mois              integer,
    permanente              boolean       not null,
    point_de_depart         varchar(32)   not null,
    en_vigueur_le           date          not null,
    reference_d_approbation varchar(300)  not null,
    consignee_par           varchar(128)  not null,
    consignee_a             timestamp     not null,
    constraint uq_regle_de_conservation_version unique (etablissement, categorie_valeur_id, version),
    constraint ck_regle_de_conservation_version check (version >= 1),
    constraint ck_regle_de_conservation_duree check (duree_mois is null
        or (duree_mois between 1 and 1200 and not permanente)),
    constraint ck_regle_de_conservation_depart check (point_de_depart in
        ('INSCRIPTION', 'DERNIERE_ACTIVITE', 'FIN_DU_DERNIER_EPISODE', 'DATE_DE_L_ENTREE'))
);
create index ix_regle_de_conservation_etablissement on regle_de_conservation (etablissement);

comment on table regle_de_conservation is 'Calendrier de conservation (Devis 16.19) : une version de la règle d''une catégorie, tirée d''un calendrier approuvé; en ajout seul.';
comment on column regle_de_conservation.identifiant is 'Identifiant de la version.';
comment on column regle_de_conservation.etablissement is 'Établissement dont c''est le calendrier (etablissement.code).';
comment on column regle_de_conservation.categorie_valeur_id is 'Catégorie de donnée ou de document (valeur_referentiel.id, type categorie-de-conservation).';
comment on column regle_de_conservation.version is 'Numéro de la version pour cette catégorie, à partir de 1.';
comment on column regle_de_conservation.duree_mois is 'Durée de conservation en mois (1 à 1200); NULL : à fixer par l''établissement, ou conservation permanente.';
comment on column regle_de_conservation.permanente is 'Vrai : conservation permanente, rien n''est épuré.';
comment on column regle_de_conservation.point_de_depart is 'Fait dont court la durée : INSCRIPTION, DERNIERE_ACTIVITE, FIN_DU_DERNIER_EPISODE (dossier de l''usager) ou DATE_DE_L_ENTREE (journal).';
comment on column regle_de_conservation.en_vigueur_le is 'Jour, au calendrier de l''établissement, où la version entre en vigueur.';
comment on column regle_de_conservation.reference_d_approbation is 'Référence du calendrier de conservation approuvé dont la règle est tirée.';
comment on column regle_de_conservation.consignee_par is 'Compte qui a consigné la version.';
comment on column regle_de_conservation.consignee_a is 'Consignation de la version (UTC).';

create table gel_de_conservation (
    identifiant         uuid          primary key,
    etablissement       varchar(32)   not null references etablissement (code),
    usager              uuid,
    categorie_valeur_id uuid          references valeur_referentiel (id),
    motif               varchar(1000) not null,
    autorite            varchar(300)  not null,
    pose_par            varchar(128)  not null,
    pose_a              timestamp     not null,
    constraint ck_gel_de_conservation_cible check ((usager is null) <> (categorie_valeur_id is null))
);
create index ix_gel_de_conservation_etablissement on gel_de_conservation (etablissement);

comment on table gel_de_conservation is 'Gel de conservation (« legal hold », Devis 16.19) : tant qu''il n''est pas levé, aucune épuration n''atteint l''usager ou la catégorie visés; en ajout seul.';
comment on column gel_de_conservation.identifiant is 'Identifiant du gel.';
comment on column gel_de_conservation.etablissement is 'Établissement (etablissement.code).';
comment on column gel_de_conservation.usager is 'Usager gelé (usager.identifiant), ou NULL pour le gel d''une catégorie.';
comment on column gel_de_conservation.categorie_valeur_id is 'Catégorie gelée (valeur_referentiel.id), ou NULL pour le gel d''un usager.';
comment on column gel_de_conservation.motif is 'Motif de la pose.';
comment on column gel_de_conservation.autorite is 'Autorité dont procède la pose (tribunal, commissaire, contentieux…) et sa référence.';
comment on column gel_de_conservation.pose_par is 'Compte qui a posé le gel.';
comment on column gel_de_conservation.pose_a is 'Pose du gel (UTC).';

create table levee_de_gel (
    gel           uuid          primary key references gel_de_conservation (identifiant),
    etablissement varchar(32)   not null references etablissement (code),
    motif         varchar(1000) not null,
    autorite      varchar(300)  not null,
    levee_par     varchar(128)  not null,
    levee_a       timestamp     not null
);

comment on table levee_de_gel is 'Levée d''un gel de conservation, une au plus par gel; en ajout seul.';
comment on column levee_de_gel.gel is 'Gel levé (gel_de_conservation.identifiant).';
comment on column levee_de_gel.etablissement is 'Établissement (etablissement.code).';
comment on column levee_de_gel.motif is 'Motif de la levée.';
comment on column levee_de_gel.autorite is 'Autorité dont procède la levée et sa référence.';
comment on column levee_de_gel.levee_par is 'Compte qui a levé le gel.';
comment on column levee_de_gel.levee_a is 'Levée du gel (UTC).';

create table proposition_d_epuration (
    identifiant   uuid          primary key,
    etablissement varchar(32)   not null references etablissement (code),
    proposee_par  varchar(128)  not null,
    proposee_a    timestamp     not null
);
create index ix_proposition_d_epuration_etablissement on proposition_d_epuration (etablissement, proposee_a desc);

comment on table proposition_d_epuration is 'Proposition d''épuration selon le calendrier de conservation (Devis 16.19) : rien n''est détruit avant son approbation; en ajout seul.';
comment on column proposition_d_epuration.identifiant is 'Identifiant de la proposition.';
comment on column proposition_d_epuration.etablissement is 'Établissement (etablissement.code).';
comment on column proposition_d_epuration.proposee_par is 'Compte qui a proposé, ou « ordonnanceur » pour l''épuration planifiée.';
comment on column proposition_d_epuration.proposee_a is 'Proposition (UTC).';

create table element_d_epuration (
    proposition   uuid          not null references proposition_d_epuration (identifiant),
    rang          integer       not null,
    etablissement varchar(32)   not null references etablissement (code),
    objet         varchar(32)   not null,
    usager        uuid,
    echeance      date          not null,
    volume        bigint        not null,
    fondement     varchar(2000) not null,
    primary key (proposition, rang),
    constraint ck_element_d_epuration_objet check (
        (objet = 'DOSSIER_DE_L_USAGER' and usager is not null)
        or (objet = 'JOURNAL_D_UTILISATION' and usager is null)),
    constraint ck_element_d_epuration_volume check (volume >= 0)
);

comment on table element_d_epuration is 'Ce qu''une proposition d''épuration propose de détruire, et sur quel fondement; en ajout seul.';
comment on column element_d_epuration.proposition is 'Proposition (proposition_d_epuration.identifiant).';
comment on column element_d_epuration.rang is 'Rang de l''élément dans la proposition, à partir de 1.';
comment on column element_d_epuration.etablissement is 'Établissement (etablissement.code).';
comment on column element_d_epuration.objet is 'DOSSIER_DE_L_USAGER ou JOURNAL_D_UTILISATION.';
comment on column element_d_epuration.usager is 'Usager dont le dossier est échu (usager.identifiant); NULL pour le journal.';
comment on column element_d_epuration.echeance is 'Jour où le dossier est devenu échu; pour le journal, seuil : les entrées antérieures à ce jour sont échues.';
comment on column element_d_epuration.volume is 'Un pour un dossier; nombre d''entrées visées pour le journal.';
comment on column element_d_epuration.fondement is 'Règles du calendrier appliquées, version et référence d''approbation comprises.';

create table decision_d_epuration (
    proposition   uuid          primary key references proposition_d_epuration (identifiant),
    etablissement varchar(32)   not null references etablissement (code),
    approuvee     boolean       not null,
    decidee_par   varchar(128)  not null,
    decidee_a     timestamp     not null,
    motif         varchar(1000),
    constraint ck_decision_d_epuration_motif check (approuvee or motif is not null)
);

comment on table decision_d_epuration is 'Approbation ou refus d''une proposition d''épuration, une seule par proposition; en ajout seul.';
comment on column decision_d_epuration.proposition is 'Proposition décidée (proposition_d_epuration.identifiant).';
comment on column decision_d_epuration.etablissement is 'Établissement (etablissement.code).';
comment on column decision_d_epuration.approuvee is 'Vrai : approuvée et exécutée; faux : refusée.';
comment on column decision_d_epuration.decidee_par is 'Compte qui a décidé; jamais celui qui a proposé, pour une approbation.';
comment on column decision_d_epuration.decidee_a is 'Décision (UTC).';
comment on column decision_d_epuration.motif is 'Motif; obligatoire pour un refus.';

create table rapport_d_epuration (
    proposition   uuid          primary key references decision_d_epuration (proposition),
    etablissement varchar(32)   not null references etablissement (code),
    executee_par  varchar(128)  not null,
    debut         timestamp     not null,
    fin           timestamp     not null
);

comment on table rapport_d_epuration is 'Rapport d''exécution d''une épuration approuvée (Devis 16.19); en ajout seul.';
comment on column rapport_d_epuration.proposition is 'Proposition exécutée (decision_d_epuration.proposition).';
comment on column rapport_d_epuration.etablissement is 'Établissement (etablissement.code).';
comment on column rapport_d_epuration.executee_par is 'Compte qui a approuvé, et donc exécuté.';
comment on column rapport_d_epuration.debut is 'Début de l''exécution (UTC).';
comment on column rapport_d_epuration.fin is 'Fin de l''exécution (UTC).';

create table resultat_d_epuration (
    proposition   uuid          not null references rapport_d_epuration (proposition),
    rang          integer       not null,
    etablissement varchar(32)   not null references etablissement (code),
    issue         varchar(16)   not null,
    detail        varchar(2000) not null,
    instruction   uuid          references instruction_destruction (identifiant),
    volume        bigint,
    primary key (proposition, rang),
    constraint ck_resultat_d_epuration_issue check (issue in ('DETRUIT', 'EPARGNE', 'ECHEC'))
);

comment on table resultat_d_epuration is 'Résultat de l''exécution, élément par élément; en ajout seul.';
comment on column resultat_d_epuration.proposition is 'Rapport (rapport_d_epuration.proposition).';
comment on column resultat_d_epuration.rang is 'Rang de l''élément de la proposition.';
comment on column resultat_d_epuration.etablissement is 'Établissement (etablissement.code).';
comment on column resultat_d_epuration.issue is 'DETRUIT, EPARGNE (gel posé, règle allongée, déjà détruit) ou ECHEC (effacement annulé).';
comment on column resultat_d_epuration.detail is 'Pourquoi, en clair.';
comment on column resultat_d_epuration.instruction is 'Instruction de destruction consignée pour un dossier détruit (instruction_destruction.identifiant), dont le journal d''effacement fait foi.';
comment on column resultat_d_epuration.volume is 'Lignes effacées (dossier) ou entrées retirées (journal), si l''élément a été détruit.';

create table ancre_du_journal (
    identifiant        uuid          primary key,
    etablissement      varchar(32)   not null references etablissement (code),
    epuration          uuid          not null references decision_d_epuration (proposition),
    jusqu_au           timestamp     not null,
    rang               bigint        not null,
    empreinte          varchar(128)  not null,
    entrees_epurees    bigint        not null,
    posee_a            timestamp     not null,
    transaction_de_pose bigint
);
create index ix_ancre_du_journal_etablissement on ancre_du_journal (etablissement, rang desc);

comment on table ancre_du_journal is 'Ancre de la chaîne du journal d''utilisation après épuration (ADR-0013, ADR-0036) : la vérification repart du rang et de l''empreinte de la dernière entrée retirée; en ajout seul.';
comment on column ancre_du_journal.identifiant is 'Identifiant de l''ancre.';
comment on column ancre_du_journal.etablissement is 'Établissement (etablissement.code).';
comment on column ancre_du_journal.epuration is 'Épuration approuvée qui a retiré les entrées (decision_d_epuration.proposition).';
comment on column ancre_du_journal.jusqu_au is 'Seuil (UTC) : seules des entrées antérieures ont été retirées.';
comment on column ancre_du_journal.rang is 'Rang de la dernière entrée scellée retirée; 0 si aucune entrée scellée ne l''a été.';
comment on column ancre_du_journal.empreinte is 'Empreinte SHA-256 de cette entrée : la première entrée restante doit la désigner.';
comment on column ancre_du_journal.entrees_epurees is 'Nombre d''entrées retirées par cette épuration, antérieures au scellement comprises.';
comment on column ancre_du_journal.posee_a is 'Pose de l''ancre (UTC).';
comment on column ancre_du_journal.transaction_de_pose is 'Transaction PostgreSQL qui a posé l''ancre : la base n''ouvre le journal qu''à elle.';

--changeset telesoin:082-conservation-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Devis 16.19, 16.14 (ADR-0036) : registres de la conservation en ajout seul; le journal d'utilisation cède à l'épuration approuvée, par son début seulement, sous ancre.
--
-- Les neuf tables refusent toute modification, suppression et troncature, sauf la suppression par la
-- destruction de fin de contrat de leur établissement (051), vérifiée par la base.
--
-- Le journal d'utilisation (041, 051) admet désormais une seconde suppression : celle d'une épuration
-- en cours, qui s'annonce par le paramètre local « telesoin.epuration_du_journal_en_cours » (l'ancre
-- qu'elle vient de poser) et que la base vérifie elle-même : l'ancre est de l'établissement de la
-- ligne, posée dans la transaction même, rattachée à une proposition APPROUVÉE et pas encore
-- exécutée (aucun rapport); la ligne est antérieure au seuil de l'ancre, et, si elle est scellée, de
-- rang au plus celui de l'ancre. Retirer une entrée au milieu de la chaîne reste donc impossible.
alter table ancre_du_journal alter column transaction_de_pose set default txid_current();

create function conservation_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement) then
            return old;
        end if;
    end if;
    raise exception 'Les registres de la conservation sont en ajout seul : % refusé sur %.', tg_op, tg_table_name;
end;
$$;

comment on function conservation_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature des registres de la conservation (Devis 16.19), sauf la suppression par la destruction de fin de contrat de leur établissement (FONC-S07).';

create trigger regle_de_conservation_ajout_seul before update or delete on regle_de_conservation
    for each row execute function conservation_en_ajout_seul();
create trigger regle_de_conservation_sans_troncature before truncate on regle_de_conservation
    for each statement execute function conservation_en_ajout_seul();
create trigger gel_de_conservation_ajout_seul before update or delete on gel_de_conservation
    for each row execute function conservation_en_ajout_seul();
create trigger gel_de_conservation_sans_troncature before truncate on gel_de_conservation
    for each statement execute function conservation_en_ajout_seul();
create trigger levee_de_gel_ajout_seul before update or delete on levee_de_gel
    for each row execute function conservation_en_ajout_seul();
create trigger levee_de_gel_sans_troncature before truncate on levee_de_gel
    for each statement execute function conservation_en_ajout_seul();
create trigger proposition_d_epuration_ajout_seul before update or delete on proposition_d_epuration
    for each row execute function conservation_en_ajout_seul();
create trigger proposition_d_epuration_sans_troncature before truncate on proposition_d_epuration
    for each statement execute function conservation_en_ajout_seul();
create trigger element_d_epuration_ajout_seul before update or delete on element_d_epuration
    for each row execute function conservation_en_ajout_seul();
create trigger element_d_epuration_sans_troncature before truncate on element_d_epuration
    for each statement execute function conservation_en_ajout_seul();
create trigger decision_d_epuration_ajout_seul before update or delete on decision_d_epuration
    for each row execute function conservation_en_ajout_seul();
create trigger decision_d_epuration_sans_troncature before truncate on decision_d_epuration
    for each statement execute function conservation_en_ajout_seul();
create trigger rapport_d_epuration_ajout_seul before update or delete on rapport_d_epuration
    for each row execute function conservation_en_ajout_seul();
create trigger rapport_d_epuration_sans_troncature before truncate on rapport_d_epuration
    for each statement execute function conservation_en_ajout_seul();
create trigger resultat_d_epuration_ajout_seul before update or delete on resultat_d_epuration
    for each row execute function conservation_en_ajout_seul();
create trigger resultat_d_epuration_sans_troncature before truncate on resultat_d_epuration
    for each statement execute function conservation_en_ajout_seul();
create trigger ancre_du_journal_ajout_seul before update or delete on ancre_du_journal
    for each row execute function conservation_en_ajout_seul();
create trigger ancre_du_journal_sans_troncature before truncate on ancre_du_journal
    for each statement execute function conservation_en_ajout_seul();

create function epuration_du_journal_en_cours(etablissement_vise varchar, rang_vise bigint,
                                              survenu_vise timestamp) returns boolean
    language plpgsql stable as $$
declare
    annoncee text := current_setting('telesoin.epuration_du_journal_en_cours', true);
begin
    if etablissement_vise is null or survenu_vise is null or annoncee is null
       or annoncee !~ '^[0-9a-f-]{36}$' then
        return false;
    end if;
    return exists (select 1 from ancre_du_journal a
                   join decision_d_epuration d on d.proposition = a.epuration and d.approuvee
                   where a.identifiant = annoncee::uuid
                     and a.etablissement = etablissement_vise
                     and a.transaction_de_pose = txid_current()
                     and survenu_vise < a.jusqu_au
                     and (rang_vise is null or rang_vise <= a.rang)
                     and not exists (select 1 from rapport_d_epuration r where r.proposition = a.epuration));
end;
$$;

comment on function epuration_du_journal_en_cours(varchar, bigint, timestamp) is 'Vrai si la transaction exécute une épuration approuvée du journal de cet établissement, dont l''ancre, posée dans la transaction même, couvre cette entrée (antérieure au seuil, de rang au plus celui de l''ancre) (ADR-0036).';

create or replace function journal_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement)
           or epuration_du_journal_en_cours(old.etablissement, old.rang, old.survenu_a) then
            return old;
        end if;
    end if;
    raise exception 'Le journal d''utilisation est en ajout seul : % refusé.', tg_op;
end;
$$;
