export const shopCategories = [
  { key: 'brush', label: '毛笔', icon: 'EditPen' },
  { key: 'paper', label: '纸张', icon: 'Document' },
  { key: 'ink', label: '墨汁', icon: 'Pouring' },
  { key: 'inkstone', label: '砚台', icon: 'Collection' },
  { key: 'set', label: '套装', icon: 'Star' },
]

export const shopBanner = {
  title: '书法必备套装 限时8折',
  subtitle: '精选正宗文房四宝，助力书法学习之路',
  image: shopHero,
}

export const shopProducts = [
  {
    id: 1,
    name: '狼毫中楷笔',
    category: 'brush',
    price: 28,
    image: productBrush,
    featured: true,
    size: 'normal',
  },
  {
    id: 2,
    name: '宣纸练习100张',
    category: 'paper',
    price: 45,
    image: productPaper,
    featured: true,
    size: 'normal',
  },
  {
    id: 3,
    name: '优质墨汁500ml',
    category: 'ink',
    price: 32,
    image: productInk,
    featured: true,
    size: 'normal',
  },
  {
    id: 4,
    name: '初学者专属套装',
    category: 'set',
    price: 128,
    image: productSet,
    featured: true,
    size: 'wide',
  },
  {
    id: 5,
    name: '天然砚台小学生款',
    category: 'inkstone',
    price: 68,
    image: productInkstone,
    featured: true,
    size: 'wide',
  },
]
import shopHero from '../assets/shop/shop-hero.webp'
import productBrush from '../assets/shop/product-brush.webp'
import productPaper from '../assets/shop/product-paper.webp'
import productInk from '../assets/shop/product-ink.webp'
import productSet from '../assets/shop/product-set.webp'
import productInkstone from '../assets/shop/product-inkstone.webp'
