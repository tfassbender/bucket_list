import {
  closestCenter, DndContext, KeyboardSensor, PointerSensor, TouchSensor, useSensor, useSensors, type DragEndEvent,
} from '@dnd-kit/core'
import {
  arrayMove, SortableContext, sortableKeyboardCoordinates, useSortable, verticalListSortingStrategy,
} from '@dnd-kit/sortable'
import { CSS } from '@dnd-kit/utilities'
import type { ReactNode } from 'react'
import type { Item } from '../../api/types'
import styles from './ItemList.module.css'
import type { DragProps } from './ItemRow'

interface SortableItemListProps {
  items: Item[]
  onMove: (itemId: string, afterItemId: string | null) => void
  renderItem: (item: Item, drag: DragProps) => ReactNode
}

/**
 * Drag-and-drop reordering by handle, with mouse, touch (long press, so scrolling still works) and keyboard.
 * The result is sent as "move X after Y" rather than a full order (doc/sync.md, "Reorder").
 */
export function SortableItemList({ items, onMove, renderItem }: SortableItemListProps) {
  const sensors = useSensors(
    useSensor(PointerSensor, { activationConstraint: { distance: 5 } }),
    useSensor(TouchSensor, { activationConstraint: { delay: 200, tolerance: 8 } }),
    useSensor(KeyboardSensor, { coordinateGetter: sortableKeyboardCoordinates }),
  )

  function onDragEnd({ active, over }: DragEndEvent) {
    if (!over || active.id === over.id) return
    const ids = items.map((item) => item.id)
    const reordered = arrayMove(ids, ids.indexOf(String(active.id)), ids.indexOf(String(over.id)))
    const index = reordered.indexOf(String(active.id))
    onMove(String(active.id), index === 0 ? null : reordered[index - 1])
  }

  return (
    <DndContext sensors={sensors} collisionDetection={closestCenter} onDragEnd={onDragEnd}>
      <SortableContext items={items.map((item) => item.id)} strategy={verticalListSortingStrategy}>
        <ul className={styles.items}>
          {items.map((item) => <SortableRow key={item.id} item={item} renderItem={renderItem} />)}
        </ul>
      </SortableContext>
    </DndContext>
  )
}

function SortableRow({ item, renderItem }: { item: Item; renderItem: SortableItemListProps['renderItem'] }) {
  const { attributes, listeners, setNodeRef, setActivatorNodeRef, transform, transition, isDragging } =
    useSortable({ id: item.id })
  const style = { transform: CSS.Transform.toString(transform), transition }
  return (
    <li ref={setNodeRef} style={style}>
      {renderItem(item, { handleRef: setActivatorNodeRef, handleProps: { ...attributes, ...listeners }, dragging: isDragging })}
    </li>
  )
}
