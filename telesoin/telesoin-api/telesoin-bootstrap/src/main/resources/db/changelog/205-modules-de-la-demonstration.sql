--liquibase formatted sql

--changeset vina:205-modules-de-la-demonstration contextFilter:demo runOnChange:true
--comment: Les établissements de démonstration offrent tous les modules déclarés : la démonstration montre le produit entier.
--
-- La migration 035 n'avait activé que les modules d'origine; ceux qui sont venus depuis — demandes, horaires,
-- planification, services rendus, charges, interfaces, facturation, partenaires, tournée — n'étaient offerts à aucun
-- établissement de démonstration, et la démonstration taisait le cœur du soutien à domicile. Les modules socles n'y
-- figurent pas : ils sont toujours actifs.
--
-- Idempotente : un module déjà présent, actif ou désactivé à dessein, n'est pas touché. Rejouée quand la liste change
-- (runOnChange) : ModulesDeLaDemonstrationTest exige qu'elle nomme chaque module non socle du catalogue.
insert into tenant_module (etablissement, module_cle, effectif_du)
select e.code, m.cle, current_date
from etablissement e
cross join (values
    ('organisation'), ('usager'), ('questionnaires'), ('prise-en-charge'), ('telesurveillance'), ('dossier-sante'),
    ('education'), ('espace-usager'), ('objets-connectes'), ('communication'), ('rapports'), ('ia-assistance'),
    ('demandes'), ('horaires'), ('planification'), ('services-rendus'), ('charges'), ('interfaces'), ('facturation'),
    ('partenaires'), ('terrain')
) as m (cle)
where e.code in ('SQ-CN', 'SQ-AT')
  and not exists (select 1 from tenant_module t where t.etablissement = e.code and t.module_cle = m.cle);
