// GTM voltage-tier smithing templates, inspired by the template-driven
// progression of the "Infinite Template" modpack. No assets or code from that
// pack are bundled here; the template chain and texture/language files are ours.

const CmnhVoltageTiers = [
  { id: 'ulv', name: 'ULV' },
  { id: 'lv', name: 'LV' },
  { id: 'mv', name: 'MV' },
  { id: 'hv', name: 'HV' },
  { id: 'ev', name: 'EV' },
  { id: 'iv', name: 'IV' },
  { id: 'luv', name: 'LuV' },
  { id: 'zpm', name: 'ZPM' },
  { id: 'uv', name: 'UV' },
  { id: 'uhv', name: 'UHV' },
  { id: 'uev', name: 'UEV' },
  { id: 'uiv', name: 'UIV' },
  { id: 'uxv', name: 'UXV' },
  { id: 'opv', name: 'OpV' },
  { id: 'max', name: 'MAX' }
];

StartupEvents.registry('item', event => {
  event.create('cmnh:blank_voltage_template', 'smithing_template')
    .displayName('Blank Voltage Template')
    .appliesTo('Voltage Template Progression')
    .ingredients('GT Machine Hull')
    .appliesToSlotDescription('Add a blank voltage template')
    .ingredientsSlotDescription('Add a machine hull')
    .equipmentIcons()
    .ingotAndCrystalIcons();

  CmnhVoltageTiers.forEach(tier => {
    event.create(`cmnh:${tier.id}_smithing_template`, 'smithing_template')
      .displayName(`${tier.name} Smithing Template`)
      .appliesTo('Voltage Template Progression')
      .ingredients('GT Machine Hull')
      .appliesToSlotDescription('Add a blank voltage template')
      .ingredientsSlotDescription(`Add a ${tier.name} machine hull`)
      .equipmentIcons()
      .ingotAndCrystalIcons();
  });
});
