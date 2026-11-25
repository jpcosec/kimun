const icons = import.meta.glob('/node_modules/lucide/icons/{anchor,arrow-down-left,arrow-up-right,bold,book-open,box,check,chevron-right,chevrons-up-down,circle-dot,code,file-text,folder-open,git-commit-horizontal,history,italic,layers,link-2,list,lock-keyhole,maximize,menu,minus,network,plus,quote,redo-2,search,undo-2,x}.svg', {
  eager: true, query: '?raw', import: 'default',
})

export function icon(name) {
  const svg = icons['/node_modules/lucide/icons/' + name + '.svg']
  return svg ? '<span class="icon" aria-hidden="true">' + svg + '</span>' : ''
}
