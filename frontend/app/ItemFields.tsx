const categories = [
  "Electronics", "Keys", "Wallet", "Water Bottle", "Clothing",
  "Jewelry", "Glasses", "Bag", "Documents", "Other",
];

const locations = [
  "Clubhouse", "Fitness Center", "Lobby", "Parking Garage",
  "Laundry Room", "Pool", "Courtyard", "Other",
];

export default function ItemFields() {
  return (
    <>
      <label>
        Category
        <select name="category" required defaultValue="">
          <option value="" disabled>Select a category</option>
          {categories.map(category => (
            <option key={category} value={category}>{category}</option>
          ))}
        </select>
      </label>
      <label>
        Location
        <select name="location" required defaultValue="">
          <option value="" disabled>Select a location</option>
          {locations.map(location => (
            <option key={location} value={location}>{location}</option>
          ))}
        </select>
      </label>
    </>
  );
}
